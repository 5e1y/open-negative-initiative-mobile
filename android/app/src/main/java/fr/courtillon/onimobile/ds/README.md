# ds: the design system

Every value a screen draws with lives in `DS.kt` (direction v3, §2). Screens under `ui/` name tokens and call the
components below; `TokensTest` refuses a literal dp, sp or colour there. The debug specimen
(`src/debug/.../Specimen*.kt`, shots `ds_specimen` and `ds_specimen_landscape`) shows each component in each state.

## Tokens

| Group | Names | What they are |
|---|---|---|
| `DS.Colour` surfaces | `ground` #0D0D0D, `surface` #232323, `control` #383838, `chosen` #666666, `switchOn` #9E9E9E, `hollow` | The canvas, sheets and cards, controls and rows pressed, the chosen segment and every track, the switch's ON track, the sunk well |
| `DS.Colour` inks | `ink` #EDEDED, `ink2` #ADADAD, `inkOff` #666666 | Text and glyphs: primary, secondary, disabled. No third ink |
| `DS.Colour` signals | `accent` #0071E3 with `onAccent`, `warning`, `destructive` | One blue per screen state; orange never beside a photo; red only on a destructive confirm |
| `DS.Colour` light | `lit` (white 10 %), `hairline` (white 8 %), `shadow` (black 60 %), `scrim` (black 40 %) | The lit top edge of a raised surface, inset rules, a float's shadow, a sheet's scrim |
| `DS.Colour` film | `filmBase`, `filmInk`, `print` | The Preparing strip and the roll object's prints only |
| `DS.Ramp` | `blue`, `yellow`, `green`, `magenta`, `red`, `cyan` | Slider ramps (temperature, tint, the channels) |
| `DS.Space` | `xs` 4, `s` 8, `sm` 12, `m` 16, `ml` 20, `l` 24, `xl` 32, `xxl` 48 | The only spacing values |
| `DS.Rhythm` | `gutter` 20 (`rowInset` 8 + `rowText` 12), `float` 8, `content` 24, `label` 8, `section` 32 / `sectionBelow` 12, `keyFoot` 16, `keys`, `inline`, `under` | The spacing equation: how parts sit apart |
| `DS.Touch` | `target` 48, `row` 56, `commit` 52, `bar` 44, `compact` 40, `glyph` 24, `chevron` 20 | Sizes for the hand; nothing takes a touch under 48 |
| `DS.Corner` | `none` 0, `tile` 6, `pad` 10, `well` 12, `band` 16, `card` 20, `sheet` 28, `full` | Radii; inner = outer − inset, floor 6 |
| `DS.Stroke` | `hairline` 1, `emphasis` 2 | Line weights |
| `DS.Type` | `caption` 12/16, `body` 15/22, `bodyMedium`, `title` 19/24, `headline` 23/28, `mark` 32/32 | One family, proportional figures; tabular (`DS.Type.tabular`, `figures = true`) on live readouts only; only the Mark clamps (`markMaxScale` 1.3) |
| `DS.State` | `disabled` | The one dimming, for a control that cannot act |
| `DS.Motion` / `DS.Spring` | `press`, `chrome`, `release`; `fadeInMs` 150, `fadeOutMs` 100, `arrivalMs` 160, `sweepMs` 1200, `crossfadeMs` 90 | Three springs and the fades. `sweepMs` is the only loop. No breathing, beats, squash, rolling digits, growth or chrome dimming |
| `DS.HapticStyle` | `gapMs` 30 and each word's strength | The haptic words, at least 30 ms apart; the newest wins |
| `DS.<Component>Style` | One object per component | That component's sizes, always built from the groups above |

## Components

| Component | File | Anatomy |
|---|---|---|
| `cap()`, `Modifier.hollow` | `Relief.kt`, `Surface.kt` | The keycap face and the sunk well. Settled, never changed |
| `Button` (`ACCENT`, `NEUTRAL`, `DESTRUCTIVE`, `QUIET`; `REGULAR` 52, `SMALL`/`BAR` 44, `COMPACT`/`CHIP` 40) | `Button.kt` | A `cap()` face in a 48 target; a commit plays `commit`; `working` keeps the words and runs a sweep along the foot |
| `TextKey`, `GlyphKey`, `CloseDisc` | `Button.kt` | A quiet key; a 24 glyph in a 48 target, its name shown after a long press; the 40 close disc |
| `Tabs` | `Tabs.kt` | A segmented control: a hollow, the chosen segment a `chosen` cap with `ink` text, the others `ink2` |
| `Switch` | `Switch.kt` | A hollow; a `switchOn` track and a `surface` cap when ON, a small `chosen` disc when OFF |
| `Slider` | `Slider.kt` | A flat `chosen` track 4 dp, the value filled from its rest, a 24 dp `ink` knob, a tick at rest |
| `ValueRow`, `RadioRow`, `CountPill` | `ValueRow.kt` | A 56 row: label `ink2`, value Body Medium `ink`, a 20 chevron; a radio row with its check; a count in a `control` pill |
| `BlockHead` | `Section.kt` | A disclosure row: title Body Medium, how many values moved in a pill, the chevron turning on CHROME |
| `Group`, `Surface`, `Modifier.veil` | `Surface.kt` | A card one step above what it lies on; a raised surface with its lit top hairline |
| `Sheet` | `Sheet.kt` | A surface with radius 28, a title, the close disc, a body that scrolls and a pinned foot |
| `Progress`, `ProgressLine` | `Progress.kt`, `Objects.kt` | One 4 dp bar, `chosen` track and `ink` fill, a sweep when there is no count; the line above it reads verb and count, with the time at the right |
| `RollObject` | `Objects.kt` | A sleeve with prints fanned out of it, a frosted front and the count in a pill |
| `EntrySheet`, `EntryRow` | `Objects.kt` | A typed value: minus, field, plus, and Apply pinned at the foot |
| `Tag` | `Marks.kt` | A Caption Medium capsule over the photo, on the ground at 72 %, no hairline |
| `MenuCard`, `MenuRow`, `MenuRule` | `Menu.kt` | A floating card 240 to 280 wide, 56 rows with a check on the current one, an inset hairline between groups |
| `NoticeCapsule` | `Notice.kt` | The snackbar: an `ink` capsule with ground text, its time stretched for accessibility settings |
| `TroubleCard`, `Details` | `Trouble.kt` | A fault said in plain words, its details behind a 56 disclosure row |
| `Haptics` (`tick`, `rest`, `edge`, `commit`; `done` = commit then tick) | `Haptics.kt` | The four haptic words |
| `animatePress`, `animateChrome`, `animateArrival`, `fade` | `Motion.kt` | The springs and fades, each with a reduced-motion form |
