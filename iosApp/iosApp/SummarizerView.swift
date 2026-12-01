import SwiftUI

/// Text input at the bottom, the summary above it.
struct SummarizerView: View {
    let demo: DemoState
    @State private var text = ""

    var body: some View {
        VStack(spacing: 16) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    if demo.isSummarizing {
                        Text("Summarizing…")
                    } else if let summary = demo.summary {
                        Text(summary)
                    }

                    if let error = demo.summaryError {
                        Text("Error: \(error)").foregroundStyle(.red)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }

            HStack {
                TextField("Text to summarize", text: $text, axis: .vertical)
                    .lineLimit(1...5)
                    .textFieldStyle(.roundedBorder)
                Button("Submit") { Task { await demo.summarize(text) } }
                    .disabled(demo.isSummarizing || text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
        .padding()
        .navigationTitle("Summarize")
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview {
    NavigationStack {
        SummarizerView(demo: DemoState())
    }
}
