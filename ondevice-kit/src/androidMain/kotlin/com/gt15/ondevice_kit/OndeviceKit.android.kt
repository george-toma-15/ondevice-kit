package com.gt15.ondevice_kit

import android.content.Context
import kotlinx.io.files.Path
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

public actual class OndeviceKit(context: Context, modelUrl: String = DEFAULT_GEMMA_MODEL_URL) : AutoCloseable {
    private val model: LanguageModel = context.applicationContext.let { app ->
        GemmaModel(
            modelUrl = modelUrl,
            modelFile = Path(File(app.noBackupFilesDir, "models/" + modelUrl.substringAfterLast('/')).path),
            runner = LiteRtLmRunner(app.cacheDir),
        )
    }

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun getModelStatus(): ModelStatus = model.getStatus()

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun downloadModel(onProgress: (downloadedBytes: Long) -> Unit): Unit =
        model.download(onProgress)

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun summarize(text: String): String = model.generate(summarizePrompt(text))

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun describeImage(image: ByteArray): String = model.generate(DESCRIBE_IMAGE_PROMPT, image)

    actual override fun close(): Unit = model.close()
}
