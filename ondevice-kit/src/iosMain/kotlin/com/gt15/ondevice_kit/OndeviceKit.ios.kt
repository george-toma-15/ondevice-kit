package com.gt15.ondevice_kit

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.files.Path
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import kotlin.coroutines.cancellation.CancellationException

/**
 * Pick the model when creating it:
 * - `OndeviceKit(gemmaRunner:)`: Gemma, downloaded by the library and run with LiteRT-LM. Works on more devices,
 *   same model and behaviour as Android, but a ~2.6 GB download.
 * - `OndeviceKit(foundationModel:)`: Apple Foundation Models. No download, but only iOS 26+ on Apple Intelligence
 *   devices with Apple Intelligence turned on, and a 4096-token context.
 */
public actual class OndeviceKit private constructor(private val model: LanguageModel) : AutoCloseable {

    public constructor(gemmaRunner: GemmaRunner, modelUrl: String) :
        this(GemmaModel(modelUrl, modelFileFor(modelUrl), SwiftGemmaRunner(gemmaRunner)))

    public constructor(gemmaRunner: GemmaRunner) : this(gemmaRunner, DEFAULT_GEMMA_MODEL_URL)

    public constructor(foundationModel: FoundationModel) : this(FoundationLanguageModel(foundationModel))

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun getModelStatus(): ModelStatus = model.getStatus()

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun downloadModel(onProgress: (downloadedBytes: Long) -> Unit): Unit =
        model.download(onProgress)

    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun summarize(text: String): String = model.generate(summarizePrompt(text))

    @OptIn(ExperimentalObjCRefinement::class)
    @HiddenFromObjC
    @Throws(OndeviceKitException::class, CancellationException::class)
    public actual suspend fun describeImage(image: ByteArray): String = model.generate(DESCRIBE_IMAGE_PROMPT, image)

    /** [imageData] is an encoded image file (JPEG, PNG, …), e.g. `Data(contentsOf: fileURL)`. */
    @Throws(OndeviceKitException::class, CancellationException::class)
    public suspend fun describeImage(imageData: NSData): String = describeImage(imageData.toByteArray())

    actual override fun close(): Unit = model.close()
}

/**
 * Application Support/models/<file>, excluded from iCloud backup: the system never purges it, unlike Caches.
 */
@OptIn(ExperimentalForeignApi::class)
private fun modelFileFor(modelUrl: String): Path {
    val fileManager = NSFileManager.defaultManager
    val supportDir = fileManager.URLForDirectory(NSApplicationSupportDirectory, NSUserDomainMask, null, true, null)
        ?: throw OndeviceKitException("Application Support directory is not available")
    val modelsDir = supportDir.URLByAppendingPathComponent("models", isDirectory = true)!!
    fileManager.createDirectoryAtURL(modelsDir, withIntermediateDirectories = true, attributes = null, error = null)
    modelsDir.setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    return Path(modelsDir.path!!, modelUrl.substringAfterLast('/'))
}
