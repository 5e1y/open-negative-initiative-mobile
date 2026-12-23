# ONI Mobile — working notes

ONI on the phone (owner's call, 2026-12-17): film negatives prepared and edited with the desktop's own engine, in an
ultra simple interface. Every hard part lives in Rust, in the `oni-mobile-ffi` crate of
`5e1y/open-negative-initiative-rs`, checked out beside this repository, whose own `CLAUDE.md` rules any change there; this
repository holds only a thin Kotlin interface over it (UniFFI), Android first (`android/`, Compose).

## Read by subject

The owner's decisions, screen by screen, lie in these files, each with its date or its round (`r28` is the owner's list
28; code comments cite them the same way). Read the one a change touches before writing it; a new decision goes there.

| Before touching | Read |
|---|---|
| The scope, the ground, a sheet, the phone's turn, a key's look, a movement | `docs/decisions/screens.md` |
| The open photo: its bar, its tools and gestures, its loading, the film base's point | `docs/decisions/editor.md` |
| The pockets, the grid, the way from one to the other | `docs/decisions/home-and-grid.md` |
| Prepare, the conversion, single photos | `docs/decisions/colour-and-single-photos.md` |
| An export, sharing, what is written beside the photos | `docs/decisions/export-and-files.md` |
| The engine's build, the APK, a workflow, the parked iPhone app | `docs/build.md` |
| A token or a component of the design system | `android/app/src/main/java/fr/courtillon/onimobile/ds/README.md` |

## What every change keeps

- **The engine decides, the phone draws.** `Core::panel` lists the blocks and controls `oni_params` lays on the open photo;
  each gesture goes back as a command. No parameter is named in Kotlin.
- **The desktop's sidecars.** The phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes to the desktop
  and back. Files are read in place, never copied, never rewritten; a single photo's sidecar lies in the app's own
  folder, never beside the photo.
- **Every value a screen draws with is in `ds/`**: no literal dp, sp, colour, gap or movement under `ui/` (`TokensTest` and
  the `lint-rules` module refuse one). Everything is flat but the canisters, the pockets and the prints' shadow (owner's call, 2026-12-19, r28).
- **The look is the owner's own, not Material's**: where a design skill or guide asks for Material components, colour roles,
  dynamic colour, an emulator's capture or a `DESIGN.md`, the decisions files and `ds/README.md` win and stand in for it.
- **Nothing is out of reach** (owner's call, 2026-12-17), and the tools are one tier, an effect opening in the row's own place (2026-12-23); what is left to the desktop is
  listed in `docs/decisions/screens.md`.
- **Work of a roll or a photo left never lands on the next** (owner, 2026-12-18), and a gesture is one undo step.
- **Every screen follows the phone's turn and the system's reduced motion**: a movement has its still form.
- **Every text is in `res/values` (English) and `res/values-fr`.**
- **Committed on purpose**: the UniFFI Kotlin bindings, checked against the Rust output, and the debug keystore, so every
  APK installs over the last.
- **Nothing private goes into this public repository**: no email address, no machine or account detail.

## Build and test

**No change waits on a build** (owner's hard rule, 2026-12-22): seconds, or only the part that changed is built, tested or
checked. Never the whole suite, the whole APK or a CI run between two steps, nor a turn spent waiting on one; say what was
left out, it runs whole at a milestone. A step that goes past a minute is a fault of the tooling, to fix at its source.

`scripts/gradle` prints what failed, one line, and the log's path; it finds the SDK, waits its turn beside other worktrees,
and reads Maven Central's mirror in a cloud container.

| Command | What it does |
|---|---|
| `scripts/gradle kotlin` | Compiles the app: the loop's command |
| `scripts/gradle touched [BASE]` | The tests a change reaches, the nearest first, and what it leaves out: the loop's tests |
| `scripts/gradle test [CLASS...]` | Unit tests, all or those whose class holds the word |
| `scripts/gradle shots [CLASS...]` | Screens drawn on the JVM into `android/app/src/test/snapshots/images`, to look at |
| `scripts/build-android-rust.sh` | The engine for arm64 and its Kotlin bindings, after any change of `oni-mobile-ffi`; `--ship` for a published APK alone |
| `scripts/gradle apk` | The APK of a change to try: the release without R8 nor its lint, `android/app/build/outputs/apk/day/app-day.apk` |
| `scripts/gradle ship` | The APK to publish, whole and shrunk, `android/app/build/outputs/apk/release/app-release.apk` |
| `scripts/gradle debug-apk` | The debug one, several times slower on the phone: for a debugger alone |

The app runs on the owner's phone alone, never on an emulator here: say what only the phone can show.

Search with `rg`: it leaves out what `.ignore` names (the generated bindings, the parked iPhone app), which `grep -r` reads
whole. `roll/RollModel.kt` and `ds/DS.kt` run to thousands of lines: find the function first, then read its lines.

## Known gaps

No crop yet: rotation, mirror and straightening only. A zoom reads LibRaw's half-size decode, never a whole demosaic
(owner's call, 2026-12-19), so a deep zoom is soft.

## Roadmap

Crop; tablets.
