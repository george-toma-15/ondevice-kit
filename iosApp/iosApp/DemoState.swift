import Foundation
import Observation
import OndeviceKit
import PhotosUI
import SwiftUI

enum ModelChoice: Hashable {
    case gemma
    case foundationModels
}

/// The iOS counterpart of the Android demo's MainViewModel.
@MainActor
@Observable
final class DemoState {
    /// nil before iOS 26, where Foundation Models doesn't exist.
    let foundationModelsKit: OndeviceKit?
    private let gemmaKit = OndeviceKit.gemma()

    var choice: ModelChoice = .gemma {
        didSet {
            summary = nil
            summaryError = nil
            imageDescription = nil
            imageError = nil
            downloadedBytes = nil
        }
    }
    private(set) var status: ModelStatus?
    private(set) var downloadedBytes: Int64?
    private(set) var error: String?
    private(set) var canRetry = false
    private(set) var summary: String?
    private(set) var isSummarizing = false
    private(set) var summaryError: String?
    private(set) var imageDescription: String?
    private(set) var isDescribingImage = false
    private(set) var imageError: String?

    init() {
        if #available(iOS 26.0, *) {
            foundationModelsKit = OndeviceKit.foundationModels()
        } else {
            foundationModelsKit = nil
        }
    }

    private var kit: OndeviceKit? {
        choice == .gemma ? gemmaKit : foundationModelsKit
    }

    func refreshStatus() async {
        status = nil
        error = nil
        canRetry = false
        guard let kit else {
            status = .unavailable
            return
        }
        do {
            status = try await kit.getModelStatus()
        } catch {
            status = .unavailable
            show(error)
        }
    }

    func downloadModel() async {
        guard let kit else { return }
        status = .downloading
        error = nil
        canRetry = false
        do {
            try await kit.downloadModel(progress: { [weak self] bytes in self?.downloadedBytes = bytes })
            await refreshStatus()
        } catch {
            show(error)
        }
    }

    func summarize(_ text: String) async {
        guard let kit else { return }
        isSummarizing = true
        summary = nil
        summaryError = nil
        defer { isSummarizing = false }
        do {
            summary = try await kit.summarize(text: text)
        } catch {
            summaryError = Self.exception(from: error)?.message ?? error.localizedDescription
        }
    }

    func describeImage(_ item: PhotosPickerItem) async {
        guard let kit else { return }
        isDescribingImage = true
        imageDescription = nil
        imageError = nil
        defer { isDescribingImage = false }
        do {
            guard let image = try await item.loadTransferable(type: Data.self) else {
                imageError = "Couldn't load the selected photo"
                return
            }
            imageDescription = try await kit.describeImage(imageData: image)
        } catch {
            imageError = Self.exception(from: error)?.message ?? error.localizedDescription
        }
    }

    private func show(_ error: Error) {
        let exception = Self.exception(from: error)
        self.error = exception?.message ?? error.localizedDescription
        canRetry = exception?.isRetryable ?? false
    }

    private static func exception(from error: Error) -> OndeviceKitException? {
        (error as NSError).kotlinException as? OndeviceKitException
    }
}
