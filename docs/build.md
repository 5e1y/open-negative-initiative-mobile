# Building and shipping

Read before building the engine or the APK, or changing a workflow. The commands of every day are in `CLAUDE.md`.

- **Local first**: the APK is built on a Mac or in a session's Linux container (`scripts/build-android-rust.sh`, then
  `scripts/gradle apk`), which needs the Android SDK and NDK, cargo-ndk, a JDK 17 and Python 3. The
  **Android** workflow is `workflow_dispatch` only and checks out the Rust repository with the deploy key
  `ONI_RS_DEPLOY_KEY`; never block on it.
- **A version** is `versionName` in `android/app/build.gradle.kts`, raised in a commit of its own; `versionCode` is 1000 +
  the workflow's run number, so a hand's build (45) installs over no published one.
- **A `ship` run publishes its APK** as the GitHub release `android-<versionCode>`, the latest one being what the app's
  update key installs (`update/`, owner's call, 2026-12-22). Run `ship` only on a branch the owner should get.
- **The APK run is the release build** (`scripts/gradle apk`): shrunk by R8 and compiled ahead of time from its Baseline
  Profile, where Android runs a debuggable app's Kotlin uncompiled. It is signed with the debug key, so either installs over the other.
- **The day's engine is built on the `app` profile** of the Rust workspace, which rebuilds only what changed; `--ship` (the
  workflow's `ship`) builds it on `phone`, optimised across every crate, minutes slower, for the APK published alone (owner's call,
  2026-12-22: no change waits on a build). Either is stripped of its names; the whole library is kept in `android/build/symbols`, which a crash's addresses are read against.
- **Android first** (Kotlin and Compose, `android/`, arm64 only, minSdk 30, GPU through Vulkan).
- **GPUI was tried and left** (owner's call, 2026-12-17): its Android port's input did not work.
- **The UniFFI Kotlin bindings are committed** and checked against the Rust output; `tools/uniffi-bindgen` of the
  Rust repository generates them.
- **The debug keystore is committed on purpose**, so every APK installs over the last.
- **`ds/Studio.kt` is written by `scripts/ds-studio.py`** from the studio's tokens, `ONI_RS` naming the Rust repository;
  `--check` fails once they differ.

## The iPhone app, parked

`ONIMobile/` is the remote of an earlier design. It builds against `oni-link-ffi`, which the Rust repository no longer holds:
its TestFlight workflow and its build scripts could no longer run and are gone, the last of them in this repository's
history at `184a4d6`. Should it come back: without an accepted Xcode licence, `xcodebuild` and XcodeGen refuse to run,
the app is then built straight from the toolchain, and `cargo` needs `CC`, `CXX`, `AR` and the linker pointed into
`XcodeDefault.xctoolchain`.
