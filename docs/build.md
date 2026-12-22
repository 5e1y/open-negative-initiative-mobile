# Building and shipping

Read before building the engine or the APK, or changing a workflow.

- **Local first**: the APK is built on a Mac (`scripts/build-android-rust.sh`, then Gradle). The
  **Android** workflow is `workflow_dispatch` only and checks out the Rust repository with the deploy key
  `ONI_RS_DEPLOY_KEY`; never block on it.
- Without an accepted Xcode licence, `xcodebuild` and XcodeGen refuse to run: `scripts/run-simulator.sh`
  builds the iPhone app straight from the toolchain, and `cargo` needs `CC`, `CXX`, `AR` and the linker
  pointed into `XcodeDefault.xctoolchain`.
- A debug APK is published as a GitHub prerelease `android-debug-<sha>`.
- **Android first** (Kotlin and Compose, `android/`, arm64 only, minSdk 30, GPU through Vulkan). The iPhone app
  (`ONIMobile/`) is the remote of an earlier design, parked.
- **GPUI was tried and left** (owner's call, 2026-12-17): its Android port's input did not work.
- **The UniFFI Kotlin bindings are committed** and checked against the Rust output; `tools/uniffi-bindgen` of the
  Rust repository generates them.
- **The debug keystore is committed on purpose**, so every APK installs over the last.
