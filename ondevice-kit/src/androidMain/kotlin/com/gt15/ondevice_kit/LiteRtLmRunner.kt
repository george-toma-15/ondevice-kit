package com.gt15.ondevice_kit

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Runs a `.litertlm` model with LiteRT-LM's Kotlin API. [GemmaModel] calls it one prompt at a time.
 */
internal class LiteRtLmRunner(private val cacheDir: File) : ModelRunner {
    private var engine: Engine? = null

    override suspend fun generate(modelPath: String, prompt: String, image: ByteArray?): String =
        withContext(Dispatchers.IO) {
            val engine = engine ?: createEngine(modelPath).also { engine = it }
            val contents = if (image == null) {
                Contents.of(prompt)
            } else {
                Contents.of(Content.ImageBytes(image), Content.Text(prompt))
            }
            try {
                engine.createConversation().use { it.sendMessage(contents).toString() }
            } catch (e: LiteRtLmJniException) {
                throw OndeviceKitException(e.message, e)
            }
        }

    override fun close() {
        engine?.close()
        engine = null
    }

    /**
     * Loading takes seconds; tries the GPU first and falls back to the CPU on devices without a usable GPU.
     */
    private fun createEngine(modelPath: String): Engine {
        var lastError: Exception? = null
        for (backend in listOf(Backend.GPU(), Backend.CPU())) {
            val engine = Engine(
                EngineConfig(modelPath = modelPath, backend = backend, visionBackend = backend, cacheDir = cacheDir.path)
            )
            try {
                engine.initialize()
                return engine
            } catch (e: Exception) {
                engine.close()
                lastError = e
            }
        }
        throw OndeviceKitException("Could not load the model: ${lastError?.message}", lastError)
    }
}
