# ONI Mobile

ONI on the phone: film negatives prepared and edited with the desktop's own engine, on Android.

- **Home**, two spaces. **Rolls**: every roll opened, as a pile of its prints; **Open** takes one folder of scans in the
  system's picker. **Photos**: single photos in a grid, no roll needed; **Add** takes them from the gallery or the files.
  No library, no projects.
- **Prepare**, full screen: the film type (colour or black and white negative), its stock and a flat-field, then, for black
  and white or a roll to be measured, the window laid on the roll's frames.
- **The editor**: the photo nearly whole (pinch to zoom, swipe to change photo, hold to compare with the photo before any
  edit), then one control at a time over the row of effects: the film base, Filtration, Colour and its automatic balance,
  Lighting, Tone and its papers, Effects, rotation, straightening and mirror, with undo and redo.
- **Export**: the photo or the whole roll in sRGB, JPEG or 16-bit TIFF, in the roll's `exports` folder.

The edits are written in the desktop's sidecars beside a roll's files, so a roll edited on the phone opens on the desktop
as it was left. The engine is the `oni-mobile-ffi` crate of
[open-negative-initiative-rs](https://github.com/5e1y/open-negative-initiative-rs), exported to Kotlin with UniFFI;
it renders on the phone's GPU through Vulkan.

## Android

The APK is built locally. The **Android** workflow (Actions, Run workflow) builds the same debug APK on
demand and keeps it as the run's `oni-mobile-apk` artifact. Open it on the phone and allow installs from
that source once. Every APK is signed with the committed `android/app/debug.keystore`, so a newer one
installs over the last.

To build locally you need the Android SDK and NDK, a JDK 17, [cargo-ndk](https://github.com/bbqsrc/cargo-ndk), Python 3, and
`open-negative-initiative-rs` next to this repository (or `ONI_RS=/path/to/open-negative-initiative-rs`). The SDK is found
in `ANDROID_HOME`, `android/local.properties` or its usual folder:

```sh
scripts/build-android-rust.sh   # the engine: jniLibs/arm64-v8a and the Kotlin bindings
scripts/gradle test             # the unit tests
scripts/gradle apk              # android/app/build/outputs/apk/debug/app-debug.apk
```

The screens draw with the design system in `ds/` ([its notes](android/app/src/main/java/fr/courtillon/onimobile/ds/README.md)).
[`CLAUDE.md`](CLAUDE.md) and [`docs/`](docs/decisions/screens.md) hold the working notes and the design decisions.

## iPhone

`ONIMobile/` holds the iPhone remote of an earlier design, parked: it builds against `oni-link-ffi`, which the Rust
repository no longer holds.
