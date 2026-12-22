# Building and shipping

Read before building the engine or the APK, or changing a workflow. The commands of every day are in `CLAUDE.md`.

- **Local first**: the APK is built on a Mac or in a session's Linux container (`scripts/build-android-rust.sh`, then
  `scripts/gradle apk`), which needs the Android SDK and NDK, cargo-ndk, a JDK 17 and Python 3. The
  **Android** workflow is `workflow_dispatch` only and checks out the Rust repository with the deploy key
  `ONI_RS_DEPLOY_KEY`; never block on it.
- **A version** is `versionName` and the fallback of `versionCode` in `android/app/build.gradle.kts`, both raised in a commit of
  their own; a debug APK is published as a GitHub prerelease `android-debug-<sha>`.
- **Android first** (Kotlin and Compose, `android/`, arm64 only, minSdk 30, GPU through Vulkan).
- **GPUI was tried and left** (owner's call, 2026-12-17): its Android port's input did not work.
- **The UniFFI Kotlin bindings are committed** and checked against the Rust output; `tools/uniffi-bindgen` of the
  Rust repository generates them.
- **The debug keystore is committed on purpose**, so every APK installs over the last.
- **`ds/Studio.kt` is written by `scripts/ds-studio.py`** from the studio's tokens, `ONI_RS` naming the Rust repository;
  `--check` fails once they differ. `ds/Tokens.kt` is what is left of the Slint app's tokens: `scripts/ds-tokens.py` cannot
  run again, its source gone.

## The iPhone app, parked

`ONIMobile/` is the remote of an earlier design. It builds against `oni-link-ffi`, which the Rust repository no longer holds, so
neither `scripts/build-rust.sh`, `scripts/run-simulator.sh` nor the TestFlight workflow can run until one is written
again. Should it come back: without an accepted Xcode licence, `xcodebuild` and XcodeGen refuse to run,
`scripts/run-simulator.sh` builds the app straight from the toolchain, and `cargo` needs `CC`, `CXX`, `AR` and the linker
pointed into `XcodeDefault.xctoolchain`.
