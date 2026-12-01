import PhotosUI
import SwiftUI

struct ImageDescriptionView: View {
    let demo: DemoState
    @State private var selection: PhotosPickerItem?

    var body: some View {
        VStack(spacing: 16) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    if demo.isDescribingImage {
                        Text("Describing…")
                    } else if let description = demo.imageDescription {
                        Text(description)
                    }

                    if let error = demo.imageError {
                        Text("Error: \(error)").foregroundStyle(.red)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }

            // .compatible: HEIC photos arrive as JPEG, which both models can decode.
            PhotosPicker("Choose image", selection: $selection, matching: .images, preferredItemEncoding: .compatible)
                .buttonStyle(.borderedProminent)
                .disabled(demo.isDescribingImage)
        }
        .padding()
        .navigationTitle("Describe image")
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: selection) { _, item in
            guard let item else { return }
            selection = nil // so picking the same photo again triggers a new description
            Task { await demo.describeImage(item) }
        }
    }
}

#Preview {
    NavigationStack {
        ImageDescriptionView(demo: DemoState())
    }
}
