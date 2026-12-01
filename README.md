A Kotlin Multiplatform library for Android and iOS that wraps on-device AI capabilities behind a common API,
so they can be easily used in KMP projects. Includes demo apps for both platforms.

### Capabilities

- **Text summarization**: `summarize(text)` returns a short summary of the given text.
- **Image description**: `describeImage(image)` describes an encoded image (JPEG, PNG, …) in a few sentences.
- **Model management**: `getModelStatus()` and `downloadModel(onProgress)` check whether the model is ready
  and download it when needed.

Everything runs on the device; no prompt or image leaves it.

### Models

| Model | Platforms | Notes |
|---|---|---|
| [Gemma 4 E2B](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) via [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) | Android, iOS | Downloaded by the library on first use (~2.6 GB) from Hugging Face. Runs on the GPU, falling back to the CPU. Apache-2.0. |
| [Apple Foundation Models](https://developer.apple.com/documentation/foundationmodels) | iOS | Built into the OS: no download. iOS 26+ on Apple Intelligence devices; image description needs iOS 27+. |

On iOS you choose the model by picking the matching Swift package product (see below).

* [/ondevice-kit](./ondevice-kit/src) is the library. Public API lives in
  [commonMain](./ondevice-kit/src/commonMain/kotlin); platform implementations in `androidMain` / `iosMain`.
* [/swift](./swift) holds the Swift half of the iOS library, shipped as a Swift package ([Package.swift](./Package.swift)).
* [/androidApp](./androidApp) is the Android demo (Compose).
* [/iosApp](./iosApp/iosApp) is the iOS demo (SwiftUI). It compiles the [/swift](./swift) sources directly.

### Using it on Android

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        maven("https://george-toma-15.github.io/ondevice-kit/maven")
    }
}

// build.gradle.kts
dependencies {
    implementation("com.gt15:ondevice-kit:0.1.0")
}
```

### Using it on iOS

Add this repository as a Swift package and pick a product:

- `OndeviceKitGemma`: Gemma downloaded by the library (~2.6 GB) and run with LiteRT-LM. Adds ~46 MB to the app.
- `OndeviceKitFoundationModels`: Apple Foundation Models. No download, but iOS 26+ on Apple Intelligence devices only.

```swift
import OndeviceKitGemma            // or OndeviceKitFoundationModels

let kit = OndeviceKit.gemma()      // or OndeviceKit.foundationModels()
if try await kit.getModelStatus() == .downloadable {
    try await kit.downloadModel(progress: { bytes in print(bytes) })
}
let summary = try await kit.summarize(text: article)
```

### Building the library

- Publish to Maven Local: `./gradlew :ondevice-kit:publishToMavenLocal` (→ `com.gt15:ondevice-kit`)
- iOS XCFramework: `./gradlew :ondevice-kit:assembleOndeviceKitReleaseXCFramework`
  (→ `ondevice-kit/build/XCFrameworks/release/`)
- Release: `scripts/release.sh 0.2.0` publishes the library to the Maven repository on the `gh-pages` branch
  (served by GitHub Pages), builds and zips the XCFramework, points `Package.swift` at the matching GitHub release,
  and prints the commands to push and upload it. Nothing leaves your machine until you run those.
- Swift package against local Kotlin changes: `Package.swift` uses the debug XCFramework from this checkout whenever
  it exists, so run `./gradlew :ondevice-kit:assembleOndeviceKitDebugXCFramework` once (and after Kotlin changes).
  Swift Package Manager caches that decision: if the package was resolved before the first build, reset it
  (`swift package reset`, or reset package caches in your IDE).

### Running the demo apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and
options:

- Android app: `./gradlew :androidApp:assembleDebug`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- All: `./gradlew :ondevice-kit:allTests`
- Android tests: `./gradlew :ondevice-kit:testAndroidHostTest`
- iOS tests: `./gradlew :ondevice-kit:iosSimulatorArm64Test`

### License

Licensed under the [Apache License 2.0](./LICENSE).
