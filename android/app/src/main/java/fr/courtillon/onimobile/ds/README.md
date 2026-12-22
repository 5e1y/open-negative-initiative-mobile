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
| `DS.Motion` | The springs and fades; `Motion.kt` holds the verbs that read them, each with its form under reduced motion |
| `DS.<Component>Style`, `*Style.kt` | One object a component, built from the groups above |
| `splash_mark.xml` | The opening's mark, written by `scripts/splash-mark.py` from the desktop's logo: never edit |
| `Studio.kt` | The studio's tokens, written by `scripts/ds-studio.py`: never edit |

## Components

| Part | File |
|---|---|
| Keys: `Button`, `TextKey`, `GlyphKey`, `CloseDisc`; `IconButton` in a bar; `Chip` | `Button.kt`, `BarKey.kt`, `Chip.kt` |
| The tools: `Blob` (the slider), `Steps`, `Wheel`, `Tabs`, `Switch` | the file of each name |
| Rows: `ValueRow` | `ValueRow.kt` |
| Surfaces: `Surface`, `Group`, `veil`, `Hollow` | `Surface.kt` |
| Sheets and menus: `Sheet`, `LazySheet`, `MenuCard`, `MenuRow`, `Popover`, `PopoverRow`, `Dialog` | `Sheet.kt`, `Menu.kt`, `Popover.kt`, `Dialog.kt` |
| Words: `Label`, `Head`, `Mark`, `Figure`, `Odometer`, `Tag` | `Label.kt`, `Figure.kt`, `Odometer.kt`, `Marks.kt` |
| The waits, one darkroom: `bathed`, `bathPass`, `developed`, `safelight`; `filmPull`; `PaperBath`, `Waiting`; `DryingLine`; the small one, `Spinner` | `Bath.kt`, `FilmPull.kt`, `PaperBath.kt`, `DryingLine.kt`, `Spinner.kt`; their tokens in `DarkroomStyle.kt` |
| A wait's words, notices, faults: `ProgressWords`, `NoticeCapsule`, `TroubleCard` | `Objects.kt`, `Notice.kt`, `Trouble.kt` |
| Film and prints: `Pile`, `Print`, the measuring window, the loupe | `Pile.kt`, `Print.kt`, `MeasuringWindow.kt`, `Loupe.kt` |
| Flights between screens: `Flight` and its modifiers | `Flight.kt` |
| Glyphs: `Icons`, `effectIcon` and the like, the Trinil loader | `Icon.kt`, `EffectGlyph.kt`, `Trinil.kt` |
| Haptics: the words a hand feels, spaced apart | `Haptics.kt` |

A component no screen uses any more is taken out, its shelf of the specimen with it.
