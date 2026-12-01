package com.gt15.ondevice_kit

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readByteArray
import kotlinx.io.buffered
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GemmaModelTest {
    private val dir = Path(SystemTemporaryDirectory, "ondevice-kit-test-${Random.nextLong()}")
    private val modelFile = Path(dir, "models/model.litertlm")
    private val partFile = Path("$modelFile.part")
    private val bytes = ByteArray(3 * 1024 * 1024) { it.toByte() }

    private val runner = object : ModelRunner {
        var lastCall: Pair<String, String>? = null
        var lastImage: ByteArray? = null
        override suspend fun generate(modelPath: String, prompt: String, image: ByteArray?): String {
            lastCall = modelPath to prompt
            lastImage = image
            return "summary"
        }
        override fun close() {}
    }

    private fun model(status: HttpStatusCode = HttpStatusCode.OK) = GemmaModel(
        modelUrl = "https://example.com/model.litertlm",
        modelFile = modelFile,
        runner = runner,
        httpClient = HttpClient(MockEngine { respond(ByteReadChannel(bytes), status) }),
    )

    @Test
    fun downloadsModelThenRunsPromptsOnIt() = runTest {
        val model = model()
        assertEquals(ModelStatus.Downloadable, model.getStatus())
        assertFailsWith<OndeviceKitException> { model.generate("too early") }

        val progress = mutableListOf<Long>()
        model.download { progress += it }

        assertContentEquals(bytes, SystemFileSystem.source(modelFile).buffered().use { it.readByteArray() })
        assertEquals(bytes.size.toLong(), progress.last())
        assertFalse(SystemFileSystem.exists(partFile))
        assertEquals(ModelStatus.Ready, model.getStatus())

        assertEquals("summary", model.generate("prompt"))
        assertEquals(modelFile.toString() to "prompt", runner.lastCall)

        val image = byteArrayOf(1, 2, 3)
        model.generate("describe", image)
        assertContentEquals(image, runner.lastImage)
    }

    @Test
    fun serverErrorIsRetryableAndLeavesNothingBehind() = runTest {
        val model = model(HttpStatusCode.ServiceUnavailable)

        val e = assertFailsWith<OndeviceKitException> { model.download {} }

        assertTrue(e.isRetryable)
        assertFalse(SystemFileSystem.exists(modelFile))
        assertFalse(SystemFileSystem.exists(partFile))
        assertEquals(ModelStatus.Downloadable, model.getStatus())
    }

    @Test
    fun missingFileIsNotRetryable() = runTest {
        val e = assertFailsWith<OndeviceKitException> { model(HttpStatusCode.NotFound).download {} }
        assertFalse(e.isRetryable)
    }
}
