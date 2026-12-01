// swift-tools-version: 6.0
import Foundation
import PackageDescription

// The Kotlin library, built by Gradle as OndeviceKit.xcframework.
// - Releases: the zip attached to a GitHub release (scripts/release-swift-package.sh updates both lines below).
// - This checkout: the local build, once `./gradlew :ondevice-kit:assembleOndeviceKitDebugXCFramework` has run.
//   Build output is gitignored, so anyone installing the package from GitHub always gets the release.
let releaseUrl = "https://github.com/george-toma-15/ondevice-kit/releases/download/0.0.0/OndeviceKit.xcframework.zip"
let releaseChecksum = "0000000000000000000000000000000000000000000000000000000000000000"

let localXCFramework = "ondevice-kit/build/XCFrameworks/debug/OndeviceKit.xcframework"
let hasLocalBuild = FileManager.default.fileExists(atPath: Context.packageDirectory + "/" + localXCFramework)

let kotlinLibrary: Target = hasLocalBuild
    ? .binaryTarget(name: "OndeviceKit", path: localXCFramework)
    : .binaryTarget(name: "OndeviceKit", url: releaseUrl, checksum: releaseChecksum)

let package = Package(
    name: "OndeviceKit",
    platforms: [.iOS(.v15)],
    products: [
        // Gemma, downloaded by the library and run with LiteRT-LM (adds ~46 MB to the app).
        .library(name: "OndeviceKitGemma", targets: ["OndeviceKitGemma"]),
        // Apple Foundation Models (iOS 26+, Apple Intelligence devices). No extra dependencies.
        .library(name: "OndeviceKitFoundationModels", targets: ["OndeviceKitFoundationModels"]),
    ],
    dependencies: [
        .package(url: "https://github.com/google-ai-edge/LiteRT-LM", exact: "0.19.1"),
    ],
    targets: [
        kotlinLibrary,
        .target(
            name: "OndeviceKitGemma",
            dependencies: ["OndeviceKit", .product(name: "LiteRTLM", package: "LiteRT-LM")],
            path: "swift/OndeviceKitGemma"
        ),
        .target(
            name: "OndeviceKitFoundationModels",
            dependencies: ["OndeviceKit"],
            path: "swift/OndeviceKitFoundationModels"
        ),
    ]
)
