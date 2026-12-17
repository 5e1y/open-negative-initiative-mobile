# ONI Mobile — working notes

ONI on the phone (owner's call, 2026-12-17): one roll at a time, prepared and edited with the desktop's own engine,
an ultra simple interface. `README.md` says how to build. Every hard part lives in Rust, in the `oni-mobile-ffi` crate
of `5e1y/open-negative-initiative-rs`, checked out next to this repository; this repository holds only a thin Kotlin
interface over it (UniFFI).

## Decisions

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then the measuring window); the editor is the photo
  on top (pinch zoom, Compare while held), the strip under it, the parameters below. Negatives alone, colour and
  black and white; sRGB alone. Left to the desktop: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.
- **The desktop's sidecars**: the phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes from the
  phone to the desktop and back. Its files are read in place (all-files access), never copied.
- **The panel is laid by the engine**: `Core::panel` lists the blocks and controls `oni_params` lays on the open
  photo; the phone draws them and sends each gesture back as a command. No parameter is named in Kotlin.
- **Android first** (Kotlin and Compose, `android/`, arm64 only, minSdk 29, GPU through Vulkan). The iPhone app
  (`ONIMobile/`) is the remote of an earlier design, parked.
- **GPUI was tried and left** (owner's call, 2026-12-17): its Android port's input did not work.
- **The UniFFI Kotlin bindings are committed** and checked against the Rust output; `tools/uniffi-bindgen` of the
  Rust repository generates them.
- **The debug keystore is committed on purpose**, so every APK installs over the last.

## Build and release

- **Local first**: the APK is built on a Mac (`scripts/build-android-rust.sh`, then Gradle). The
  **Android** workflow is `workflow_dispatch` only and checks out the Rust repository with the deploy key
  `ONI_RS_DEPLOY_KEY`; never block on it.
- Without an accepted Xcode licence, `xcodebuild` and XcodeGen refuse to run: `scripts/run-simulator.sh`
  builds the iPhone app straight from the toolchain, and `cargo` needs `CC`, `CXX`, `AR` and the linker
  pointed into `XcodeDefault.xctoolchain`.
- A debug APK is published as a GitHub prerelease `android-debug-<sha>`.
- **Nothing private goes into this public repository**: no email address, no machine or account detail.

## Known gaps

No crop yet (rotation and mirror only); the photo renders at 2400 px on its long side, so a deep zoom is soft; never
run on an emulator here, only on the owner's phone.

## Roadmap

Crop; a deep zoom rendered at full definition on the region shown; tablets.
