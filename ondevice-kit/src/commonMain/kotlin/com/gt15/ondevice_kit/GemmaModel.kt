package com.gt15.ondevice_kit

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * A Gemma model downloaded from [modelUrl] into [modelFile] and run by [runner].
 * Same download and status logic on every platform; only the runner is platform-specific.
 */
internal class GemmaModel(
    private val modelUrl: String,
    private val modelFile: Path,
    private val runner: ModelRunner,
    private val httpClient: HttpClient = HttpClient {
        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 30_000 // no overall request timeout: the file is several GB
        }
    },
) : LanguageModel {
    private val downloadLock = Mutex()
    private val generateLock = Mutex() // one prompt at a time: runners keep a single loaded engine

    override suspend fun getStatus(): ModelStatus = when {
        SystemFileSystem.exists(modelFile) -> ModelStatus.Ready
        downloadLock.isLocked -> ModelStatus.Downloading
        else -> ModelStatus.Downloadable
    }

    override suspend fun download(onProgress: (downloadedBytes: Long) -> Unit) {
        if (SystemFileSystem.exists(modelFile)) return
        if (!downloadLock.tryLock()) {
            throw OndeviceKitException("The model is already being downloaded", isRetryable = true)
        }
        try {
            downloadFile(httpClient, modelUrl, modelFile, onProgress)
        } finally {
            downloadLock.unlock()
        }
    }

    override suspend fun generate(prompt: String, image: ByteArray?): String {
        if (!SystemFileSystem.exists(modelFile)) throw OndeviceKitException("The model has not been downloaded yet")
        return generateLock.withLock { runner.generate(modelFile.toString(), prompt, image) }
    }

    override fun close() {
        runner.close()
        httpClient.close()
    }
}

/**
 * Downloads [url] to [target] through a `.part` file, so an interrupted download never looks like a model.
 * Network and disk failures are thrown as retryable [OndeviceKitException]s; cancellation stops the download.
 * An interrupted download restarts from zero.
 */
internal suspend fun downloadFile(
    client: HttpClient,
    url: String,
    target: Path,
    onProgress: (downloadedBytes: Long) -> Unit,
): Unit = withContext(Dispatchers.IO) {
    target.parent?.let { SystemFileSystem.createDirectories(it) }
    val partial = Path("$target.part")
    try {
        client.prepareGet(url).execute { response ->
            if (!response.status.isSuccess()) {
                throw OndeviceKitException(
                    "Model download failed: HTTP ${response.status.value}",
                    isRetryable = response.status.value >= 500,
                )
            }
            val channel = response.bodyAsChannel()
            SystemFileSystem.sink(partial).buffered().use { sink ->
                val buffer = ByteArray(256 * 1024)
                var total = 0L
                var lastReported = 0L
                onProgress(0)
                while (true) {
                    val read = channel.readAvailable(buffer)
                    if (read == -1) break
                    sink.write(buffer, 0, read)
                    total += read
                    if (total - lastReported >= 1024 * 1024) {
                        onProgress(total)
                        lastReported = total
                    }
                }
                onProgress(total)
            }
        }
        SystemFileSystem.atomicMove(partial, target)
    } catch (e: CancellationException) {
        throw e
    } catch (e: OndeviceKitException) {
        throw e
    } catch (e: Exception) {
        // Ktor engines and kotlinx-io report network and disk problems with different exception types.
        throw OndeviceKitException("Model download failed: ${e.message}", e, isRetryable = true)
    } finally {
        SystemFileSystem.delete(partial, mustExist = false)
    }
}
