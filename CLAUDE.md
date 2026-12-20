# ONI Mobile — working notes

ONI on the phone (owner's call, 2026-12-17): one roll at a time, prepared and edited with the desktop's own engine,
an ultra simple interface. `README.md` says how to build. Every hard part lives in Rust, in the `oni-mobile-ffi` crate
of `5e1y/open-negative-initiative-rs`, checked out next to this repository; this repository holds only a thin Kotlin
interface over it (UniFFI).

## Decisions

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then for black and white or a measure the window, then the progress: the
  roll's name in Back's bar, its film strip large in the middle, no preview; owner's list, 2026-12-19), each step's title
  in Back's bar and its step under it, no roll name, count or row label; the stock list shows each stock's canister
  under a search field; the flat-field is any file on the phone, taken in the system's picker opened at the roll's
  folder (owner's list, 2026-12-19); the editor is the photo
  nearly whole, paged by a swipe at fit, no strip (owner's list, 2026-12-18). Every screen follows the phone's turn,
  the rotation lock respected (`fullUser`), the activity kept across it so a Prepare or an export runs on; on its
  side the system's bars hide on the roll's editor and grid alike (r33) and the photo takes the whole height, the editor's bar heading a column at its right. Negatives alone, colour and
  black and white, a single photo also a digital one; sRGB alone. Left to the desktop: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.
- **Nothing is out of reach** (owner's call, 2026-12-17; laid as fixed tools since round 11): upright, one bar
  (Back, a capsule of Undo, Redo and More, then Export; Before is the long press on the photo alone), the photo centred on a stage that depends on the
  window alone, then the open control, then the effects at the screen's foot (owner's list, 2026-12-18), nothing of it
  ever moving. The parameters are one freely scrolling list of equal square swatches (84 dp, 76 compact; icon over a name of up to two lines centred in their room, never bold, every section the same grey, each on the same quiet ground, quieter than a slider's blob, that the ring alone marks when open; owner, r28, r29, r32): a tap opens
  one, the open one ringed 2 dp all round in a superellipse of 28, no fill, the name as clear of the ring below as the icon above (r27), scrolling never opens anything (owner's list, 2026-12-18), its
  slider, tabs, wheel or switch shown in a fixed zone just above the row, no name or section over it (owner's
  call, 2026-12-18 list); a choice too long for tabs is a wheel on the slider's face, turned by a drag with a tick per option or by its ‹ ›, no list (r29); a slider's keys (Auto) stand at its right (r29); from one slider to the next the blob stays put, only its value traced again from rest, never a fade, and where no blob lay it opens from its centre; a slider and a wheel (Auto, paper) share one face kept, their contents handed over on it, the drum turning in; a wheel's names are whole, at least a gap apart (owner, r33); a slider is one long squircle blob, − value + inside it (an amount filled flat from its rest, a middle one a dial ruler the finger carries, its value's tick under a fixed index; flat, the relief later, owner r27), no ↺ (owner, r24: a double tap on the track
  or the block's menu resets); a long press on an icon offers its block's menu; notices on the photo have no fade.
  The row's whole state (scroll, the open item) is fresh per roll opened (`rollKey`); work of the roll left never lands on the next (owner, 2026-12-18).
  Film nu open lays a point on the photo (photo space), dragged within its reach with the loupe over it; nothing is picked until Valider, and a set base shows Repositionner, then Valider or Annuler (owner, 2026-12-18).
  The row holds the photo's effects, led on a negative roll by the film base's pick (`Photo::has_base`), always its
  first item and set apart by a short hairline: the one roll-wide setting in it, as on the desktop (owner's call,
  2026-12-18); the roll's other settings (the engine's `Block::roll`: the Roll tab, the film's stock) are out of it for
  now, but for each channel's gain (Filtration, the photo's own: owner, 2026-12-20), and Pivoter (the straightening slider, −45° to +45°, the frame fitted to the photo as it turns, framing guides over
  the photo while a finger holds it, and a 90° key at its right; r29) and Miroir close it as
  their own group. The tiers are set apart by air alone, no rule (r29). On its side, left to right:
  a rail of keys (Back, the capsule standing, Export a round key), the photo over its open control, nothing drawn
  on it, the effects standing (owner's call, 2026-12-18). No name or section is shown over
  the control or the effects, upright or on its side (owner's list, 2026-12-18). No typed entry: − and + step one place of the shown readout (searched out from the slider's place, never a far end drawn), held they repeat
  as one undo step (owner's call, 2026-12-18 list); a slider held still turns at a quarter of its speed. A slider on notches alone (a digital photo's grain, halation,
  bloom and exposure) is the stepped slider (`ds/Steps.kt`; owner, 2026-12-20): its notches as evenly spaced dots on the blob's
  foot, the rest's ringed, the one stood on a pill; a drag walks a notch per dot's spacing with a tick, a tap lands on the dot
  under it, − and + a notch each. Undo and Redo open the effect they changed. The photo takes no
  edit: two fingers zoom and pan, a double tap goes to 100 %, a long press shows Before, a swipe down at fit leads back
  to the grid (owner, r28, r29): the photo lifted at once, going with the finger and shrinking, the bar leaving off the
  top and the tools off the foot (sideways on its side) as the grid comes, then flown from where it was let go into its
  tile, the grid's scroll keeping that tile in sight; photos change by a swipe of the photo at fit, the neighbour's tile sliding in beside it, the roll's ends a rubber band with a tick. More is a compact menu grown from its ⋯ (owner, r33): under the key upright, beside the rail on its side, the window
  dimmed lightly; rows of a glyph then words, no line anywhere (owner, r34): the photo's group and the roll's set apart by air and a
  small caption naming each, a row's press a rounded fill concentric with the card, no description under a row, one out of use greyed, its reason read aloud alone: the copy
  and paste, the open category's reset, the photo's reset, the roll's orientation and Prepare again. A hand's sweep
  through a choice is one undo step (`Core::begin_gesture` holds every command until it lifts).
- **One ground under every screen and the system's bars** (owner's call, 2026-12-17): the window is drawn edge to edge
  on the canvas #0d0d0d, the status and navigation bars transparent with no contrast scrim, every screen laid inside
  the safe area, but for the editor's photo, whose surface (or its pictures, with no surface) is the whole window: zoomed it runs under the bar and the tools,
  which have no ground of their own, the tools' foot a token off the safe area's (owner's list, 2026-12-18); upright, sheets rise from the bottom on the tools' ground, their top corners rounded. On its side a
  sheet comes from the right: a full-height side sheet against the window's end edge, sliding in and back out
  horizontally (a cross-fade under reduced motion), its start corners alone rounded, its ground under the end cutout and
  the system's bars while its content keeps to the safe area, as wide as the room right of the photo (280 to 400 dp),
  never over the photo (owner's call, 2026-12-18), but Export's, which takes half the window over the photo (r29). Screens change by a fade-through.
- **The home screen is the rolls' piles** (owner's call, 2026-12-18): ONI's mark centred and its one key; every roll an
  equal pile of its own prints (1 to 4, kept in the app's cache, `coverOf`) with its film's canister, the desktop's art
  drawn by the engine (`canister()`), over the top print's corner; one column from the top (400 dp at most, centred),
  its name centred under it and no other line (r29); the last opened first, no hero. A roll opens on
  its grid of photos (owner's call, 2026-12-18, as the Photos app), dealt from its pile (r31); a tap opens the editor, whose Back returns to the grid, the grid's Home. On its side the piles lie in one row scrolled across, each as
  wide as lets it and its name stand between the mark and the key, the row centred while it fits (r33).
- **Flat, but for the canisters** (owner's call, 2026-12-19, r28): keys, knobs, wells, groups and veils are flat
  fills (`Caps`, `Hollow`, `veil`), no relief, lit edge or cast shadow; a pressed key lays a light veil over its face.
  The canisters keep their 3D art, the pile's prints their table shadow.
- **Motion, owner's list r30** (2026-12-19): a double tap springs the view about the finger (`Core::toggled`); an edit
  that draws the photo again in place (paste, resets, Undo, Redo) holds the photo as it stood until its frame is in
  (`Core::asked_frame`, `painted_frame`), then dissolves 240 ms; Rotate turns the print a quarter and Mirror turns it
  over (a crossfade only with animations off); the framing guides fade, lingering 300 ms after the finger; one ring
  travels between swatches; a slider dragged past an end stretches like rubber and springs back; a flicked wheel runs
  on; tabs take a sliding finger; a held switch's thumb stretches; Reposition splits into Validate and Cancel; screens
  grow from 0.96 as they fade in; grid tiles arriving in sight fade in; a pile pressed lifts; a canister settles on its pile; Home's head ground follows the scroll;
  menu rows sink when held and fade out of use; a side sheet can be pushed closed; the phone's turn is the system's quarter turn, no crossfade (r33).
- **Owner's list r31** (2026-12-19): a key is a plain flat face, a press laying its veil, never sinking; the white
  balance's keys end on Custom (`keys_by_hand`), chosen, once Temperature or Tint moved by hand; the dividers between
  sections stand in the middle of the tier's height; a pile's face is its roll's own, never the photo left on
  (`pileTop`), so piles keep their look, its name close under the pile as drawn (`drawnBottom`); a roll
  opened from Home is gathered to the screen's middle over the ground, its name and a bar under it while it opens and
  its tiles are drawn, then every print is dealt onto its own tile in a shuffled order led by the pile's top photo
  (`RollArrival`), the grid showing as they land; going back, the pile's top photo's tile flies onto it; a swipe down
  from near fit covers the photo where the stage shows it.
- **Owner's list r32** (2026-12-19): the photo lifted to the grid is the one the stage stands on (`onStage`, an open
  still pending included), from the engine's own rects, the ground covering the whole stage, never a guessed place; a
  copy of the screen counts only for the lift and photo it was read for, and gives way to the tile drawn again as the
  photo left; a swipe still settling sets down before a lift; a drag down pages only nearer the horizontal. The white
  balance's keys turn on the paper's wheel. The film base's point placed owns the stage: a drag anywhere moves it by
  the finger's travel, nothing pages, pans or zooms meanwhile; a crosshair round its ring. Its loupe stays open over it
  as long as it stands, read again as each frame lands, the point shown from its photo's place before the first frame
  (owner, 2026-12-20: no tap sets it, so nothing jumps under the finger).
  A pile shows its roll's first photos in the roll's order, the first on top (`pileTiles`); going Home from the grid,
  Home is laid unseen as soon as the print flies so its pile is there to land on, and a pile-top tile out of the grid's
  sight leaves from the edge of the grid nearest its place (`Flight.reckon`).
- **A photo loads on its tile** (owner's calls, 2026-12-18, r29): while a photo opens in the editor (from the grid,
  from Home's pile, on a cold launch) the stage shows its tile, converted as the grid shows it, never the file's own
  unconverted picture; no grey shape, the bare canvas until one is drawn. It lies on the very rect the render will
  land on (`Core::placed`, read before the open), zoomed too, then dissolves over the render as the desktop's canvas
  does (240 ms, linear, a cut under reduced motion); a print flown from Home turns into it as it leaves (150 ms).
  While a finger swipes the photo (owner's list, 2026-12-18) it keeps its last render, never its tile, and the
  stage itself moves with the finger, no copy of it awaited (2026-12-19: the surface follows its view's place frame by
  frame), the neighbour's best picture sliding in beside it past the gap; one recogniser owns the stage (pinch, double tap, hold for Before
  from any point, swipe); swipes chain at any speed while an open is pending, the neighbour held until its own
  tile or ask lands, never the bare plate; only the photo landed on is opened (settings, RAW, render): an open or
  place read queued for a photo left never starts, and one ending late lands nothing, never moving the strip or stage.
- **An export runs in the background** (owner's call): the process owns it, so closing the sheet, editing, opening
  another roll or leaving the app lets it run on, its progress in the notification; one sheet says it, and "Rouleau
  exporté" ends a whole roll's export.
- **Owner's calls, 2026-12-17**: a folder holding several rolls opens the system's picker inside it, no in-app list; a
  roll card to share comes later; a switch that is on is neutral grey, never the accent; a cold launch lands on the
  last photo of the last roll, and Back leads to its grid.
- **A colour roll is prepared as single images** (owner's call, 2026-12-19): every new roll and every Prepare of a colour
  negative ends on its film step, PREPARE laying every photo on the generic C-41 film through the camera's colour matrix,
  no window and no photo read (`Core::prepare_generic`), or on its stock's own data sheet where the stock's file says so
  (Portra 800, Gold 200: owner's call, 2026-12-20), the base picked in the editor as before; black and white keeps
  the window. Once the base is answered, a card at the photo's foot offers to enhance colour accuracy across the roll:
  Dismiss leaves it for that roll, Begin opens Prepare on its window and measures the roll as before. The row's Colour
  profile, beside the film base and roll-wide as it, switches Generic C-41 (Data sheet on such a stock), Measured on the
  roll and Black only (owner's call, 2026-12-20: the picked black, no curve of any film, one span on every channel),
  each keeping its own pick (`Core::set_colour_profile`); Measured on a roll never measured opens that window. A single
  photo has the row too, without Measured. A single photo's Largeur de fenêtre (`Core::set_span_method`, owner's call, 2026-12-20) places its whites on the film's proportions fitted to its longest channel (Pellicule, the first pick's own) or each on its own extreme (Extrémités); a roll's frames share one reference, which its measure fits: the window step's two tabs (Pellicule, Extrémités) say how (`Core::prepare`'s width method, `RollModel.widthMethod`). On a single photo the accuracy card says Améliorer la précision grâce au rouleau and opens the choice of other photos (`ui/Gather.kt`, `Core::widths_ready`, `Core::improve_widths`, owner's call, 2026-12-20): each keeps its own reference, only its widths are those most of the chosen photos end at. Beside it, on a RAW laid with no frame read, the camera's matrix on or off (`Core::set_camera_matrix`, owner's call, 2026-12-20): the other decode asks the film base again. Étirement (red, green, blue), a photo's own block, narrows or widens a
  channel's window from the anchored black, the hand's way to tune Black only; a pick again keeps it.
- **Single photos** (owner's call, 2026-12-20): Home's foot holds Open a roll (the blue key) and Open photos, which
  asks Gallery (the system's photo picker) or Files (several documents), several photos at once, each read in place
  through all-files access (`photoPathOf`), one a cloud alone holds said to be downloaded first. They gather in one
  pile, "Photos seules", a folder of the app's own (`RollModel.apart`) holding their list and sidecars, never beside
  the photo (`Core::open_photos`); each is laid as its picture reads: a negative, colour or black and white, on its own
  generic film, a colour picture under no orange mask a digital photo shot on the neutral film (owner, 2026-12-20: the
  digital pipe), its Film block's effects in the row; no Prepare and no offer to measure. Its row leads with
  Type de photo, the three types in tabs, a photo misread read again at a tap (`Core::set_film`; owner, 2026-12-20), then
  the base (a negative's), then Pellicule, a sheet of the type's tabs (Couleur, N&B, Numérique: `Core::set_film`, a
  photo misread read again) over that type's stocks (`Core::set_stock`, the base kept), opened by itself once the base
  is picked.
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

No crop yet (rotation and mirror only); a zoom reads LibRaw's half-size decode, never a whole demosaic (owner's call,
2026-12-19), so a deep zoom is soft; never run on an emulator here, only on the owner's phone.

## Roadmap

Crop; tablets.
