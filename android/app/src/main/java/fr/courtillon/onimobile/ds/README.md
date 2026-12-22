# ds: the design system

Every value a screen draws with lives here, most of it in `DS.kt`; screens under `ui/` name tokens and call the components
below, and `TokensTest` refuses a literal dp, sp, colour, gap or movement there. The values are in the code, each with its
reason beside it: this file says where to look. The debug specimen (`src/debug/.../Specimen*.kt`, drawn by
`scripts/gradle shots Specimen`) shows each component in each state.

Everything is flat (owner's call, 2026-12-19, r28): a face is its fill, a press lays a light veil over it. The canisters
alone keep their 3D art, the piles' prints their table shadow.

## Tokens

| Where | What |
|---|---|
| `DS.Colour` | Surfaces (`ground`, `surface`, `control`, `chosen`, `switchOn`, `hollow`), inks (`ink`, `ink2`, `inkOff`, no third), the one blue (`accent`), `warning`, never beside a photo, `destructive`, on a confirm alone |
| `DS.Ramp` | A slider's ramps: temperature, tint, the channels |
| `DS.Space`, `DS.Rhythm` | The spacing scale, and how parts sit apart built from it |
| `DS.Touch` | Sizes for the hand: nothing takes a touch under `target` |
| `DS.Corner` | Radii; `inner` gives the one concentric inside another |
| `DS.Type` | One family; tabular figures on live readouts only; the Mark alone stops growing with the system's font size |
| `DS.Motion`, `DS.Spring` | The springs and fades; `Motion.kt` holds the verbs that read them, each with its form under reduced motion |
| `DS.<Component>Style`, `*Style.kt` | One object a component, built from the groups above |
| `Studio.kt` | The studio's tokens, written by `scripts/ds-studio.py`: never edit |
| `Tokens.kt` | What is left of the Slint app's tokens (the Lab keypad's, a few springs), frozen |

## Components

| Part | File |
|---|---|
| Keys: `Button`, `TextKey`, `GlyphKey`, `CloseDisc`; `IconButton` in a bar; `ToggleKey`, `Chip` | `Button.kt`, `BarKey.kt`, `ToggleKey.kt`, `Chip.kt` |
| The tools: `Blob`, `Slider`, `Steps`, `Wheel`, `Tabs`, `ChoiceRow`, `OptionRail`, `Switch`, `DialRow` | the file of each name |
| Rows: `ValueRow`, `RadioRow`, `CountPill`, `ActionRow`, `BlockHead` | `ValueRow.kt`, `ActionRow.kt`, `Section.kt` |
| Surfaces: `Surface`, `Group`, `veil`, `Hollow` | `Surface.kt` |
| Sheets and menus: `Sheet`, `LazySheet`, `MenuCard`, `MenuRow`, `Popover`, `PopoverRow`, `Dialog` | `Sheet.kt`, `Menu.kt`, `Popover.kt`, `Dialog.kt` |
| Words: `Label`, `Head`, `Mark`, `Figure`, `Odometer`, `RollingDigits`, `Tag` | `Label.kt`, `Figure.kt`, `Odometer.kt`, `Rolling.kt`, `Marks.kt` |
| Waits and faults: `Progress`, `ProgressLine`, `Spinner`, `NoticeCapsule`, `TroubleCard`, `WarningBand` | `Progress.kt`, `Objects.kt`, `Spinner.kt`, `Notice.kt`, `Trouble.kt`, `WarningBand.kt` |
| Film and prints: `FilmStrip`, `Pile`, `Print`, the measuring window, the loupe | `Film.kt`, `Pile.kt`, `Print.kt`, `MeasuringWindow.kt`, `Loupe.kt` |
| Flights between screens: `Flight` and its modifiers | `Flight.kt` |
| Glyphs: `Icons`, `effectIcon` and the like, the Trinil loader | `Icon.kt`, `EffectGlyph.kt`, `Trinil.kt` |
| Haptics: the words a hand feels, spaced apart | `Haptics.kt` |
