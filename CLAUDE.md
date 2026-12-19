# ONI Mobile — working notes

ONI on the phone (owner's call, 2026-12-17): one roll at a time, prepared and edited with the desktop's own engine,
an ultra simple interface. `README.md` says how to build. Every hard part lives in Rust, in the `oni-mobile-ffi` crate
of `5e1y/open-negative-initiative-rs`, checked out next to this repository; this repository holds only a thin Kotlin
interface over it (UniFFI).

## Decisions

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then the measuring window, then the progress: the
  roll's name in Back's bar, its film strip large in the middle, no preview; owner's list, 2026-12-19); the editor is the photo
  nearly whole, paged by a swipe at fit, no strip (owner's list, 2026-12-18). Every screen follows the phone's turn,
  the rotation lock respected (`fullUser`), the activity kept across it so a Prepare or an export runs on; on its
  side the system's bars hide and the photo takes the whole height, the editor's bar heading a column at its right. Negatives alone, colour and
  black and white; sRGB alone. Left to the desktop: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.
- **Nothing is out of reach** (owner's call, 2026-12-17; laid as fixed tools since round 11): upright, one bar
  (Back, a capsule of Undo, Redo and More, then Export; Before is the long press on the photo alone), the photo centred on a stage that depends on the
  window alone, then the open control, then the effects at the screen's foot (owner's list, 2026-12-18), nothing of it
  ever moving. The parameters are one freely scrolling list of equal square swatches (84 dp, 76 compact; icon over a name of up to two lines, never bold, no ground; owner, r28): a tap opens
  one, the open one ringed 2 dp all round, no fill, the name as clear of the ring below as the icon above (r27), scrolling never opens anything (owner's list, 2026-12-18), its
  slider, tabs, stepper or switch shown in a fixed zone just above the row, no name or section over it (owner's
  call, 2026-12-18 list); a slider is one long squircle blob, − value + inside it (an amount filled flat from its rest, a middle one a dial ruler the finger carries, its value's tick under a fixed index; flat, the relief later, owner r27), no ↺ (owner, r24: a double tap on the track
  or the block's menu resets); a long press on an icon offers its block's menu; notices on the photo have no fade.
  The row's whole state (scroll, the open item) is fresh per roll opened (`rollKey`); work of the roll left never lands on the next (owner, 2026-12-18).
  Film nu open lays a point on the photo (photo space), dragged within its reach with the loupe over it; nothing is picked until Valider, and a set base shows Repositionner, then Valider or Annuler (owner, 2026-12-18).
  The row holds the photo's effects, led on a negative roll by the film base's pick (`Photo::has_base`), always its
  first item and set apart by a short hairline: the one roll-wide setting in it, as on the desktop (owner's call,
  2026-12-18); the roll's other settings (the engine's `Block::roll`: the Roll tab, the film's stock) are out of it for
  now, and Pivoter (a quarter left or right) and Miroir close it as
  their own group. A discreet one-pixel hairline runs edge to edge between the tiers: upright between photo, control and
  effects with 12 of air each side, on its side between rail, photo and effects (owner's calls, 2026-12-18). On its side, left to right:
  a rail of keys (Back, the capsule standing, Export a round key), the photo over its open control, nothing drawn
  on it, the effects standing (owner's call, 2026-12-18). No name or section is shown over
  the control or the effects, upright or on its side (owner's list, 2026-12-18). No typed entry: − and + step one place of the shown readout (searched out from the slider's place, never a far end drawn), held they repeat
  as one undo step (owner's call, 2026-12-18 list); a slider held still turns at a quarter of its speed. Undo and Redo open the effect they changed. The photo takes no
  edit: two fingers zoom and pan, a double tap goes to 100 %, a long press shows Before, a swipe down at fit leads back
  to the grid, the photo following the finger into its tile (owner, r28); photos change by a swipe of the photo at fit, the neighbour's preview sliding in beside it, the roll's ends a rubber band with a tick. More, at the screen's foot, holds the copy
  and paste, the open category's reset, the photo's reset, the roll's orientation and Prepare again. A hand's sweep
  through a choice is one undo step (`Core::begin_gesture` holds every command until it lifts).
- **One ground under every screen and the system's bars** (owner's call, 2026-12-17): the window is drawn edge to edge
  on the canvas #0d0d0d, the status and navigation bars transparent with no contrast scrim, every screen laid inside
  the safe area, but for the editor's photo, whose surface (or its pictures, with no surface) is the whole window: zoomed it runs under the bar and the tools,
  which have no ground of their own, the tools' foot a token off the safe area's (owner's list, 2026-12-18); upright, sheets rise from the bottom on the tools' ground, their top corners rounded. On its side a
  sheet comes from the right: a full-height side sheet against the window's end edge, sliding in and back out
  horizontally (a cross-fade under reduced motion), its start corners alone rounded, its ground under the end cutout and
  the system's bars while its content keeps to the safe area, as wide as the room right of the photo (280 to 400 dp),
  never over the photo (owner's call, 2026-12-18). Screens change by a fade-through.
- **The home screen is the rolls' piles** (owner's call, 2026-12-18): ONI's mark and its one key; every roll an
  equal pile of its own prints (1 to 4, kept in the app's cache, `coverOf`) with its film's canister, the desktop's art
  drawn by the engine (`canister()`), over the top print's corner; the last opened first, no hero. A roll opens on
  its grid of photos (owner's call, 2026-12-18, as the Photos app), each of its pile's prints flying to its own tile, the
  others arriving ring by ring round the top one's (r28); a tap opens the editor, whose Back returns to the grid, the grid's Home. On its side the mark and the key hold a rail at the left, the
  piles the rest.
- **Flat, but for the canisters** (owner's call, 2026-12-19, r28): keys, knobs, wells, groups and veils are flat
  fills (`Caps`, `Hollow`, `veil`), no relief, lit edge or cast shadow; a pressed key lays a light veil over its face.
  The canisters keep their 3D art, the pile's prints their table shadow.
- **A photo loads on its own preview** (owner's call, 2026-12-18): while a photo opens in the editor (from the strip,
  from Home's pile, on a cold launch) the stage shows the file's own picture, a RAW's embedded JPEG exactly as the
  file holds it, turned upright and framed as the photo is (`Core::photo_preview`), a JPEG or TIFF scan read small:
  no inversion, no tile, no grey shape, the bare canvas until it is read. It lies on the very rect the render will
  land on (`Core::placed`, read before the open), zoomed too, then dissolves over the render as the desktop's canvas
  does (240 ms, linear, a cut under reduced motion); a print flown from Home turns into it as it leaves (150 ms).
  While a finger swipes the photo (owner's list, 2026-12-18) it keeps its last render, never its preview, and the
  stage itself moves with the finger, no copy of it awaited (2026-12-19: the surface follows its view's place frame by
  frame), the neighbour's best picture sliding in beside it past the gap; one recogniser owns the stage (pinch, double tap, hold for Before
  from any point, swipe); swipes chain at any speed while an open is pending, the neighbour held until its own
  preview or ask lands, never the bare plate; only the photo landed on is opened (settings, RAW, render): an open or
  preview read queued for a photo left never starts, and one ending late lands nothing, never moving the strip or stage.
- **An export runs in the background** (owner's call): the process owns it, so closing the sheet, editing, opening
  another roll or leaving the app lets it run on, its progress in the notification; one sheet says it, and "Rouleau
  exporté" ends a whole roll's export.
- **Owner's calls, 2026-12-17**: a folder holding several rolls opens the system's picker inside it, no in-app list; a
  roll card to share comes later; a switch that is on is neutral grey, never the accent; a cold launch lands on the
  last photo of the last roll, and Back leads to its grid.
- **The Flat-Field block is on the phone** (owner's call, 2026-12-18): its amount, temperature and tint are laid in
  the tools, idle with their reason and "Prepare again" until the roll's Prepare lays a mask.
- **What the phone wrote goes on at once**: an export done offers View and Share (a `FileProvider`), and the error
  dialog shares the log, so a failure seen on the phone reaches the desktop with its words.
- **The desktop's sidecars**: the phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes from the
  phone to the desktop and back. Its files are read in place (all-files access), never copied.
- **The tools are laid by the engine**: `Core::panel` lists the blocks and controls `oni_params` lays on the open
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
