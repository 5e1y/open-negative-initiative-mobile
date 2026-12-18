# ONI Mobile — working notes

ONI on the phone (owner's call, 2026-12-17): one roll at a time, prepared and edited with the desktop's own engine,
an ultra simple interface. `README.md` says how to build. Every hard part lives in Rust, in the `oni-mobile-ffi` crate
of `5e1y/open-negative-initiative-rs`, checked out next to this repository; this repository holds only a thin Kotlin
interface over it (UniFFI).

## Decisions

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then the measuring window); the editor is the photo
  nearly whole and the strip under it (beside it on a phone on its side). Every screen follows the phone's turn,
  the rotation lock respected (`fullUser`), the activity kept across it so a Prepare or an export runs on; on its
  side the system's bars hide and the editor's bar becomes a rail down the photo's left, the photo its whole height. Negatives alone, colour and
  black and white; sRGB alone. Left to the desktop: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.
- **Nothing is out of reach** (owner's call, 2026-12-17; in view in a tuner since 0.7.1): the editor's
  parameters lie in a tuner under the strip, at the thumb (on its side a column at the photo's right, beside
  the strip): a rail of every parameter by name, the lit one in a keycap lens, a dot before each one changed, over a
  capsule with its block, its value and its control (a slider, a choice, keys or a switch). A tap or a drag on the
  rail picks one. The photo's own gestures drive it, as Snapseed's: a vertical drag walks the rail, gliding on after
  a flick; a sideways drag turns the lit one (a slider by the finger's travel, finer when slow, held a moment on its
  rest; an option, a key or a switch by detents), each detent a tick and laid at once, the photo following under the
  finger; nothing lies over the photo while it turns, the bar and the strip stepping back, the tuner kept. The photo
  rises above the panel's sheet as it opens (`Core::inset`), no surface made again. Two fingers zoom and pan, a
  double tap goes to 100 %, a long press shows Before; photos change by the strip alone. The bar's Settings key lays
  the whole panel, a sheet upright and, on its side, an island over the stage's end with the roll's frames along its
  top (Settings, Export and the film base all open there, the stage never resized), so every value and key stays a
  tap away. A hand's sweep through a choice is one undo step (`Core::begin_gesture` holds every command until it
  lifts).
- **One ground under every screen and the system's bars** (owner's call, 2026-12-17): the window is drawn edge to edge
  on the canvas #0d0d0d, the status and navigation bars transparent with no contrast scrim, every screen laid inside
  the safe area; sheets rise on the panel's ground, their top corners rounded. Screens change by a short fade and scale.
- **The home screen is the rolls' covers** (owner's call, 2026-12-17): ONI's mark and its one key, the roll left last as
  a wide cover to go back into, the others in a grid; each cover is three tiles the roll's last visit kept in the
  app's cache (`coverOf`), with its photo count; on its side the mark holds the left, the rolls the right.
- **A keycap is one shape** (owner's call, 2026-12-17): a round rect in its socket, filled with the dished face, its
  walls only the light and shade each throws inside the edge, a Gaussian 3 dp wide in its wall's own tint (`Caps`), so
  no line parts the face from a wall; the slider's and the switch's knobs and the tuner's lens are drawn the same.
- **A photo loads on its own preview** (owner's call, 2026-12-18): while a photo opens in the editor (from the strip,
  from Home's cover, on a cold launch) the stage shows the file's own picture, a RAW's embedded JPEG exactly as the
  file holds it, turned upright and framed as the photo is (`Core::photo_preview`), a JPEG or TIFF scan read small:
  no inversion, no tile, no grey shape, the bare canvas until it is read. It lies on the very rect the render will
  land on (`Core::placed`, read before the open), zoomed too, then dissolves over the render as the desktop's canvas
  does (240 ms, linear, a cut under reduced motion); a cover flown from Home turns into it as it leaves (150 ms).
- **An export runs in the background** (owner's call): the process owns it, so closing the sheet, editing, opening
  another roll or leaving the app lets it run on, its progress in the notification; one sheet says it, and "Rouleau
  développé" ends a whole roll's export.
- **Owner's calls, 2026-12-17**: a folder holding several rolls opens the system's picker inside it, no in-app list; a
  roll card to share comes later; a switch that is on is neutral grey, never the accent; a cold launch lands on the
  last photo of the last roll, and Back leads to Home.
- **The Flat-Field block is on the phone** (owner's call, 2026-12-18): its amount, temperature and tint are laid on
  the panel, idle with their reason and "Prepare again" until the roll's Prepare lays a mask.
- **What the phone wrote goes on at once**: an export done offers View and Share (a `FileProvider`), and the error
  dialog shares the log, so a failure seen on the phone reaches the desktop with its words.
- **The desktop's sidecars**: the phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes from the
  phone to the desktop and back. Its files are read in place (all-files access), never copied.
- **The panel is laid by the engine**: `Core::panel` lists the blocks and controls `oni_params` lays on the open
  photo; the phone draws them and sends each gesture back as a command. No parameter is named in Kotlin.
- **Android first** (Kotlin and Compose, `android/`, arm64 only, minSdk 30, GPU through Vulkan). The iPhone app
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
