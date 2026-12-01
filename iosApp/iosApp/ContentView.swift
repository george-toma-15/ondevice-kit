import OndeviceKit
import SwiftUI

/// Model choice, status and download. Opens the features once the model is ready.
struct ContentView: View {
    @State private var demo = DemoState()

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    if demo.foundationModelsKit != nil {
                        Picker("Model", selection: $demo.choice) {
                            Text("Gemma").tag(ModelChoice.gemma)
                            Text("Apple Foundation Models").tag(ModelChoice.foundationModels)
                        }
                        .pickerStyle(.segmented)
                    }

                    Text("Status: \(demo.status.map { "\($0)" } ?? "Checking…")")

                    if demo.status == .downloadable {
                        Button("Download model") { Task { await demo.downloadModel() } }
                    }

                    if let bytes = demo.downloadedBytes {
                        Text("Downloaded: \(bytes)")
                    }

                    if let error = demo.error {
                        Text("Error: \(error)").foregroundStyle(.red)
                    }

                    if demo.canRetry {
                        Button("Retry") { Task { await demo.refreshStatus() } }
                    }

                    if demo.status == .ready {
                        NavigationLink("Summarize text") {
                            SummarizerView(demo: demo)
                        }
                        .buttonStyle(.borderedProminent)

                        NavigationLink("Describe image") {
                            ImageDescriptionView(demo: demo)
                        }
                        .buttonStyle(.borderedProminent)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding()
            }
            .navigationTitle("OndeviceKit")
        }
        .task(id: demo.choice) { await demo.refreshStatus() }
    }
}

#Preview {
    ContentView()
}
