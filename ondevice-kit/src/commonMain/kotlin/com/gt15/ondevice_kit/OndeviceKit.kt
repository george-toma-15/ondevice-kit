package com.gt15.ondevice_kit

import kotlin.coroutines.cancellation.CancellationException

/**
 * Entry point to the on-device AI features. Create one instance, hold it for as long as you need it
 * (e.g. in your DI graph), and [close] it when done.
 *
 * All features run on one local model: check [getModelStatus], call [downloadModel] once, then use the features.
 * All calls are main-safe. Failures are thrown as [OndeviceKitException].
 */
public expect class OndeviceKit : AutoCloseable {
    @Throws(OndeviceKitException::class, CancellationException::class)
    public suspend fun getModelStatus(): ModelStatus

    /**
     * Downloads the model. Where and when to run this (screen, WorkManager, etc.) is up to the caller.
     */
    @Throws(OndeviceKitException::class, CancellationException::class)
    public suspend fun downloadModel(onProgress: (downloadedBytes: Long) -> Unit = {})

    @Throws(OndeviceKitException::class, CancellationException::class)
    public suspend fun summarize(text: String): String

    /** [image] is an encoded image file (JPEG, PNG, …), as read from disk or a content URI. */
    @Throws(OndeviceKitException::class, CancellationException::class)
    public suspend fun describeImage(image: ByteArray): String

    override fun close()
}
