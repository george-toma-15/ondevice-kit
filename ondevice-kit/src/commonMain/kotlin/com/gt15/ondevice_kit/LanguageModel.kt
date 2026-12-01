package com.gt15.ondevice_kit

/**
 * The on-device model every feature runs on.
 */
internal interface LanguageModel : AutoCloseable {
    suspend fun getStatus(): ModelStatus
    suspend fun download(onProgress: (downloadedBytes: Long) -> Unit)

    /** [image] is an encoded image file (JPEG, PNG, …). */
    suspend fun generate(prompt: String, image: ByteArray? = null): String
}

/**
 * Runs prompts against a downloaded model file. One implementation per platform (LiteRT-LM).
 */
internal interface ModelRunner : AutoCloseable {
    suspend fun generate(modelPath: String, prompt: String, image: ByteArray?): String
}

/**
 * Gemma 4 E2B (~2.6 GB, Apache-2.0), the same file on Android and iOS.
 */
internal const val DEFAULT_GEMMA_MODEL_URL =
    "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"

internal fun summarizePrompt(text: String): String =
    "Summarize the following text concisely. Reply with the summary only.\n\n$text"

internal const val DESCRIBE_IMAGE_PROMPT = "Describe this image in a few sentences."
