@_exported import OndeviceKit
import CoreImage
import Foundation
import FoundationModels

/// Apple's on-device model (Foundation Models). The system downloads and manages it,
/// so `downloadModel` does nothing and `getModelStatus` reports `.downloading` until the system is done.
@available(iOS 26.0, *)
public final class AppleFoundationModel: NSObject, FoundationModel, Sendable {
    override public init() {
        super.init()
    }

    public func getStatus() async throws -> ModelStatus {
        switch SystemLanguageModel.default.availability {
        case .available:
            return .ready
        case .unavailable(.modelNotReady):
            return .downloading // Apple Intelligence is still downloading the model
        case .unavailable:
            return .unavailable // device not eligible, or Apple Intelligence turned off
        @unknown default:
            return .unavailable
        }
    }

    /// A new session per prompt: each has a 4096-token context window, shared by the image, prompt and response.
    public func generate(prompt: String, image: Data?) async throws -> String {
        guard let image else {
            return try await LanguageModelSession().respond(to: prompt).content
        }
        guard #available(iOS 27.0, *) else {
            throw AppleFoundationModelError.imagesRequireIOS27
        }
        guard let ciImage = CIImage(data: image, options: [.applyOrientationProperty: true]) else {
            throw AppleFoundationModelError.unreadableImage
        }
        return try await LanguageModelSession().respond {
            prompt
            Attachment(ciImage)
        }.content
    }
}

public enum AppleFoundationModelError: LocalizedError {
    case imagesRequireIOS27
    case unreadableImage

    public var errorDescription: String? {
        switch self {
        case .imagesRequireIOS27: "Apple's on-device model accepts images from iOS 27."
        case .unreadableImage: "The image couldn't be decoded."
        }
    }
}

@available(iOS 26.0, *)
public extension OndeviceKit {
    /// Apple Foundation Models. Check `getModelStatus()`: it is `.unavailable` on devices without
    /// Apple Intelligence, or when the user has turned it off.
    static func foundationModels() -> OndeviceKit {
        OndeviceKit(foundationModel: AppleFoundationModel())
    }
}
