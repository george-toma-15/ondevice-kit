package com.gt15.ondevice_kit

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs prompts against the downloaded Gemma `.litertlm` file. Implement it in Swift with LiteRT-LM's `Engine`
 * (its iOS API is Swift-only, so Kotlin can't call it directly). Download and status are handled by [OndeviceKit].
 */
public interface GemmaRunner {
    /** [image] is an encoded image file (JPEG, PNG, …), or null for a text-only prompt. */
    @Throws(Exception::class, CancellationException::class)
    public suspend fun generate(modelPath: String, prompt: String, image: NSData?): String

    public fun close()
}

/**
 * Apple's on-device model (Foundation Models framework, iOS 26+ on Apple Intelligence devices). Implement it in Swift
 * with `SystemLanguageModel` and `LanguageModelSession`. The system manages the model, so there is nothing to download.
 */
public interface FoundationModel {
    /**
     * Map `SystemLanguageModel.default.availability`; "model not ready" means the system is still downloading it.
     */
    @Throws(Exception::class, CancellationException::class)
    public suspend fun getStatus(): ModelStatus

    /** [image] is an encoded image file (JPEG, PNG, …), or null for a text-only prompt. Images need iOS 27. */
    @Throws(Exception::class, CancellationException::class)
    public suspend fun generate(prompt: String, image: NSData?): String
}

internal class SwiftGemmaRunner(private val runner: GemmaRunner) : ModelRunner {
    override suspend fun generate(modelPath: String, prompt: String, image: ByteArray?): String =
        rethrowAsOndeviceKitException { runner.generate(modelPath, prompt, image?.toNSData()) }

    override fun close() = runner.close()
}

internal class FoundationLanguageModel(private val model: FoundationModel) : LanguageModel {
    override suspend fun getStatus(): ModelStatus = rethrowAsOndeviceKitException { model.getStatus() }

    /**
     * Nothing to do: the system downloads Apple's model. [getStatus] reports [ModelStatus.Downloading] meanwhile.
     */
    override suspend fun download(onProgress: (downloadedBytes: Long) -> Unit) {}

    override suspend fun generate(prompt: String, image: ByteArray?): String =
        rethrowAsOndeviceKitException { model.generate(prompt, image?.toNSData()) }

    override fun close() {}
}

/**
 * Errors thrown in Swift arrive as Kotlin exceptions; give callers the library's own type.
 */
private suspend fun <T> rethrowAsOndeviceKitException(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: OndeviceKitException) {
    throw e
} catch (e: Exception) {
    throw OndeviceKitException(e.message, e)
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned {
    NSData.create(bytes = if (isEmpty()) null else it.addressOf(0), length = size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { array ->
    if (array.isNotEmpty()) array.usePinned { memcpy(it.addressOf(0), bytes, length) }
}
