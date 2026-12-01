@_exported import OndeviceKit
import Foundation
import LiteRTLM

/// Runs the Gemma model that OndeviceKit downloads, using LiteRT-LM's Swift API.
/// The engine is loaded on the first prompt (this takes a few seconds) and kept until `close()`.
public final class LiteRTGemmaRunner: NSObject, GemmaRunner, Sendable {
    private let engines = EngineLoader()

    override public init() {
        super.init()
    }

    public func generate(modelPath: String, prompt: String, image: Data?) async throws -> String {
        let engine = try await engines.engine(modelPath: modelPath)
        let conversation = try await engine.createConversation()
        let message = image.map { Message(of: .imageData($0), .text(prompt)) } ?? Message(prompt)
        return try await conversation.sendMessage(message).toString
    }

    public func close() {
        Task { await engines.unload() }
    }
}

public extension OndeviceKit {
    /// Gemma 4 E2B (~2.6 GB), downloaded from Hugging Face by `downloadModel` and run on-device with LiteRT-LM.
    static func gemma() -> OndeviceKit {
        OndeviceKit(gemmaRunner: LiteRTGemmaRunner())
    }

    /// Gemma downloaded from `modelUrl`, a `.litertlm` file you host yourself.
    static func gemma(modelUrl: String) -> OndeviceKit {
        OndeviceKit(gemmaRunner: LiteRTGemmaRunner(), modelUrl: modelUrl)
    }

    /// `downloadModel` with progress delivered on the main actor as a plain `Int64`.
    func downloadModel(progress: @escaping @MainActor @Sendable (_ downloadedBytes: Int64) -> Void) async throws {
        try await downloadModel { bytes in
            let value = bytes.int64Value
            Task { @MainActor in progress(value) }
        }
    }
}

/// Owns the loaded engine. An actor, and loading goes through one shared task,
/// so concurrent first prompts can't load the multi-GB model twice.
private actor EngineLoader {
    private var loading: Task<Engine, Error>?

    func engine(modelPath: String) async throws -> Engine {
        if let loading { return try await loading.value }
        let task = Task { try await Self.load(modelPath: modelPath) }
        loading = task
        do {
            return try await task.value
        } catch {
            loading = nil
            throw error
        }
    }

    func unload() {
        loading = nil
    }

    /// Tries the GPU (Metal) first and falls back to the CPU.
    private static func load(modelPath: String) async throws -> Engine {
        var lastError: Error?
        for backend in [Backend.gpu, Backend.cpu()] {
            let engine = Engine(
                engineConfig: try EngineConfig(
                    modelPath: modelPath, backend: backend, visionBackend: backend, cacheDir: NSTemporaryDirectory()
                )
            )
            do {
                try await engine.initialize()
                return engine
            } catch {
                lastError = error
            }
        }
        throw lastError ?? CocoaError(.featureUnsupported)
    }
}
