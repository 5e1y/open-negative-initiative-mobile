# ONI Mobile

ONI on the phone: one roll at a time, prepared and edited with the desktop's own engine, on Android.

- **Open a Roll**: one folder of scans, picked in the system's folder picker; no library, no projects.
- **Prepare the Roll**, full screen: the film type (colour or black and white negative), its stock and the photo
  taken as the flat-field, then the measuring window laid on the roll's frames.
- **The editor**: the photo on top (pinch to zoom, hold to compare with the photo before any edit), the roll's strip
  under it, the parameters below: the Roll and Colour tabs of the desktop (Filtration, Colour and its automatic
  balance, Lighting, Tone and its papers, Effects), undo and redo, rotation and mirror, the film base picked or
  skipped.
- **Export**: the photo or the whole roll in sRGB, JPEG or 16-bit TIFF, in the roll's `exports` folder.

The edits are written in the desktop's sidecars beside the files, so a roll edited on the phone opens on the desktop
as it was left. The engine is the `oni-mobile-ffi` crate of
[open-negative-initiative-rs](https://github.com/5e1y/open-negative-initiative-rs), exported to Kotlin with UniFFI;
it renders on the phone's GPU through Vulkan.

## Android

The APK is built locally. The **Android** workflow (Actions, Run workflow) builds the same debug APK on
demand and keeps it as the run's `oni-mobile-apk` artifact. Open it on the phone and allow installs from
that source once. Every APK is signed with the committed `android/app/debug.keystore`, so a newer one
installs over the last.

To build locally you need the Android SDK and NDK, [cargo-ndk](https://github.com/bbqsrc/cargo-ndk), Python 3, and
`open-negative-initiative-rs` next to this repository (or `ONI_RS=/path/to/open-negative-initiative-rs`):

```sh
ANDROID_NDK_HOME=/path/to/ndk scripts/build-android-rust.sh   # jniLibs/arm64-v8a and the Kotlin bindings
cd android && ./gradlew testDebugUnitTest assembleDebug
```

The screens draw with the design system in `ds/`, its tokens kept in `ds/Tokens.kt`.

## iPhone

`ONIMobile/` holds the iPhone remote of an earlier design, parked: it builds against `oni-link-ffi`, which the Rust
repository no longer holds.
