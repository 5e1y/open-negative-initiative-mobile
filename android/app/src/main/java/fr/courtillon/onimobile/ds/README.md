# ds: the design system

Every value a screen draws with lives here, most of it in `DS.kt`; screens under `ui/` name tokens and call the components
below, and `TokensTest` refuses a literal dp, sp, colour, gap or movement there. The values are in the code, each with its
reason beside it: this file says where to look. The debug specimen (`src/debug/.../Specimen*.kt`, drawn by
`scripts/gradle shots Specimen`) shows each component in each state.

Everything is flat (owner's call, 2026-12-19, r28): a face is its fill, a press lays a light veil over it. The canisters
alone keep their 3D art, the pockets their paper and its light, a sticker and the prints their soft shadow.

## Before a screen is drawn

The owner's brief (2026-12-22), asked of each screen in this order:

- **One object holds the screen**, the ground calm round it and the interface stepping back. Show the thing (a print, a
  ticket) rather than say it. Real photos come first; an object is drawn only where it is drawn well, and a crude likeness
  of film is worse than a blank print.
- **Realistic or flat, both are open**, mixed too, as long as each is mastered.
- **Too hard to use is no recipe to apply but a question to think through**: the smallest change first, a word or a glyph;
  then steps laid on the one screen, scrolled to; a second screen last. Never a paragraph saying why a key is there.
- **More on one screen asks more of its movement**: each step comes and goes without a fault, or it is not added.

## Tokens

| Where | What |
|---|---|
| `DS.Colour` | Surfaces (`ground`, `surface`, `control`, `chosen`, `switchOn`, `hollow`), inks (`ink`, `ink2`, `inkOff`, no third), the one accent (`accent`), `warning`, never beside a photo, `destructive`, on a confirm alone |
| `DS.Ramp` | A slider's ramps: temperature, tint, the channels |
| `DS.Space`, `DS.Rhythm` | The spacing scale, and how parts sit apart built from it |
| `DS.Touch` | Sizes for the hand: nothing takes a touch under `target` |
| `DS.Corner` | Radii; `inner` gives the one concentric inside another |
| `DS.Type` | One family; tabular figures on live readouts only; a pocket's name alone is in the display face, and stops growing with the system's font size as its pocket is full |
| `DS.Motion` | The springs and fades; `Motion.kt` holds the verbs that read them, each with its form under reduced motion |
| `DS.<Component>Style`, `*Style.kt` | One object a component, built from the groups above |
| `Studio.kt` | The studio's tokens, written by `scripts/ds-studio.py`: never edit |

## Components

| Part | File |
|---|---|
| Keys: `Button`, `TextKey`, `GlyphKey`, `CloseDisc`; `IconButton` in a bar; `Chip` | `Button.kt`, `BarKey.kt`, `Chip.kt` |
| The tools: `Blob` (the slider), `Steps`, `Wheel`, `Tabs`, `Switch`; two values in one square: `Field`, its ground baked once | the file of each name; `FieldArt.kt` |
| The crop: its formats `Formats`, its frame `windowFrame`, its zone and its pull | `CropFormats.kt`, `MeasuringWindow.kt`, `CropStyle.kt` |
| Rows: `ValueRow`; words that lead into the list under them: `Shortcuts` | `ValueRow.kt`, `Shortcuts.kt` |
| Surfaces: `Surface`, `Group`, `veil`, `Hollow` | `Surface.kt` |
| Sheets and menus: `Sheet`, `LazySheet`, `GridSheet` and its searching head `SeekHead`, `Popover`, `PopoverRow`, `Dialog` | `Sheet.kt`, `Seek.kt`, `Popover.kt`, `Dialog.kt` |
| The folder chooser: its sheet `StageSheet`, its rows' fans, the prints that fly between a row and its tiles | `Sheet.kt`, `FolderStyle.kt` |
| Words: `Label`, `Head`, `Figure`, `Odometer`, `Tag` | `Label.kt`, `Figure.kt`, `Odometer.kt`, `Marks.kt` |
| Waits and faults: `ProgressLine` (words alone), `RunWords` (an export's one line), `StepWords` and `StepCapsule` (every other wait: the mark, then the engine's step), `Spinner` (ONI's mark, moving as the step: `MarkMove`), `NoticeCapsule`, `TroubleCard` | `Objects.kt`, `RunWords.kt`, `StepWords.kt`, `Spinner.kt`, `MarkMoves.kt`, `Notice.kt`, `Trouble.kt` |
| Prepare's first step: the canisters under the pocket, the arrival, a film stuck on, the way to the window | `FilmStepStyle.kt` |
| The frame's formats under the canisters, each a piece of its own film | `FrameFormatStyle.kt` |
| A roll's pocket: `Pocket`, its look, its sheets baked then laid in perspective; the workshop's `ShapeChoice`, `PaperChoice` | `Pocket.kt`, `PocketLook.kt`, `PocketShapes.kt`, `PocketSheets.kt`, `PocketArt.kt`, `PocketStand.kt`, `PocketKept.kt`, `PocketColours.kt`, `PocketChoice.kt` |
| The pocket's movements: the way a photo takes, how long each scene lasts, a photo turned in its place | `PocketTrip.kt`, `TripStyle.kt`, `ArrivalStyle.kt`, `GatherStyle.kt`, `ConversionStyle.kt`, `Pace.kt`, `Sweep.kt` |
| The app's opening: the splash's mark, its times | `SplashMark.kt`, `OpeningStyle.kt` |
| The export's contact sheet over the pocket: its room, its way in, its pull | `ContactStyle.kt` |
| Scans parted into their photos: the table, one up close, the flight, their times; the round check `CheckDisc` | `SplitStyle.kt`, `CheckDisc.kt` |
| Film and prints: `Pile`, `Print`, the measuring window, the loupe | `Pile.kt`, `Print.kt`, `MeasuringWindow.kt`, `Loupe.kt` |
| Flights between screens: `Flight` and its modifiers | `Flight.kt` |
| Glyphs: `Icons`, `effectIcon` and the like, the Trinil loader, ONI's own drawings | `Icon.kt`, `EffectGlyph.kt`, `Trinil.kt`, `OniPaths.kt` |
| Haptics: the words a hand feels, spaced apart | `Haptics.kt` |

## Glyphs

Trinil first: a glyph it holds is added to `scripts/trinil.py`. Where it holds none, one is drawn in `assets/icons` and
`scripts/oni-icons.py` writes `OniPaths.kt`, never edited by hand. A drawing keeps Trinil's rules, of which the script checks the margin and the spacing:
strokes alone, 1.5 wide on 24, round; inside 2.25 to 21.75, its points on the 0.75 lattice where the shape allows, its axes
filling Trinil's outline for its shape (a disc 2.25 to 21.75, a square 3 to 21, a lying rectangle 2.25 by 3.75, a standing
one 3.75 by 2.25); two strokes at least 3 apart from axis to axis, two cells of the 16 grid, so 1 dp stays clear at 24 dp under a 2 dp line. A
dot is a ring of 0.75, and a letter Trinil's small one a step larger, 4.5 by 7.5. Never a fill for black or white: on the
dark ground a filled disc reads white.

A component no screen uses any more is taken out, its shelf of the specimen with it.
