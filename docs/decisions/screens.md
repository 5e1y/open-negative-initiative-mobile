# Every screen

Read before touching what all screens share: the scope, the ground, a sheet, the phone's turn, a key's look, a movement.

## Scope

- **The owner's scope**: one button opens a roll or a photo, in ONI's own chooser of folders (owner's call, 2026-12-23, `home-and-grid.md`), no projects, one roll at a time;
  Prepare is full-screen steps (the roll's pocket and its film, then for black and white or a measure the window, then the
  roll's own grid, its negatives turned one by one; `colour-and-single-photos.md`), no step count nor row label; the stock
  list is a dense grid of canisters (below); the flat-field is any file on the phone, taken in the system's picker opened at
  the roll's folder (owner's list, 2026-12-19); the editor is the photo
  nearly whole, paged by a swipe at fit, no strip (owner's list, 2026-12-18).
- **Negatives alone**, colour and black and white, a single photo also a digital one; sRGB alone.
- **Left to the desktop**: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, projects and contact sheets; and, while a photo has them at rest, Blanc abaissé, the vignette's reach, Chrome, each
  channel's gain and stretch, and a colour photo's two points (owner's call, 2027-01-01, `editor.md`).

## A wait

Owner's calls, 2026-12-22. The darkroom's bath, prints hung to dry, a book's pages, a check mark at the end: all refused.

- **No loading bar, anywhere.** A long wait is a movement of the roll's own pocket, the one its owner made (its shape, paper,
  colours and sticker), never a generic one. A short one is ONI's mark (`Spinner`), moving as what is being done (below).
- **A movement never lies**: it shows what the engine is doing, photo by photo, on the photos themselves. Nothing leaves
  the pocket that does not leave it, and no photo ever crosses the envelope's front.
- **A wait never blurs a photo**: on a slow phone a blurred photo reads as a fault, not as a wait.
- **A long wait says where it stands in words**, by photo and by the engine's real step, small and flat, under the movement.
- **One rule for every wait** (owner's yes on a mock-up, 2026-12-24: « parfois je manque d'infos sur ce qu'il se passe »):
  ONI's mark past 0.3 s, then, half a second later, the engine's step beside it in one word (`ds/StepWords.kt`): Reading,
  Black point, Measuring, Converting, counted where it goes over several photos (« Mesure · 12 sur 23 »), the
  mark's own dashes then lit in turn. `Core::doing` says the step; the screen names none of its own but a tap's.
- **The mark's movement is the step** (« Selon l'étape », on a mock-up the owner loved, 2026-12-24, asked for more drive, inertia
  and rebound; `ds/MarkMoves.kt`): a read springs the ring open into film, the black point shuts it as an iris, a conversion
  turns the half disc over as a page, a measure swings it as a needle; any other work cocks it as a lever. Each cycle leaves
  the mark at rest and comes back to it: another step asked, the one under way ends faster, then the next begins, no jump.
- **A slow disk says it is slow** (owner's yes on a mock-up, 2026-12-24: « Go pour les attentes ! »): « Attente du disque » until it
  gives anything, then the photos counted, or the share of the one file really read lighting the mark's dashes. The tile whose file
  is read wears the mark (`ReadingMark`), in the grid, in the chooser, and one by one behind a new black point.
- **What a hand touches answers at once**, before the engine: a tab slides, a swatch is ringed. The swatch or the tile being
  worked on wears the mark; no place is left blank with nothing said.
- **How long each scene lasts is ours, set in `ds/Pace.kt` alone.** Work already done still gets its whole scene; a slower
  phone's scene follows the real count. A setting or a preset shows no wait at all.
- **The movement is drawn flat, at the screen's own pixels**: the pocket's sheets are baked once, then laid in perspective.
  A photo in flight takes no shadow and one wide, light gloss: a hard edge or a dark one reads as a bug.
- **The app opens on the desktop app's mark, which comes apart into Home's own canisters** (owner's call, 2026-12-22: the
  animated mark alone was not enough; « Les pellicules », its short version, at every opening; `ui/Overture.kt`,
  `ds/OpeningStyle.kt`). The system's splash draws the mark while the process starts (`scripts/splash-mark.py` writes it) and
  hands it over whole, at the very same place (`OpeningMark.kt`). Its notches are then the canisters of the rolls in sight,
  the pockets come up from under the screen, each canister lands on its own pocket, whose prints come out as it is struck,
  and the foot follows: 1.4 s, a canister never seen from the back.
- **It holds nobody**: Home answers from the first frame, a touch hurries the rest and still does what it is meant to. The
  mark is held 0.3 s at most for pockets not made yet; one whose canister is not cut then comes up without its flight.
- **Its other forms**: a Home with no roll has its own pocket and canister; the photos' space comes up whole; a launch on a
  photo keeps its own way in (`Return.kt`), the mark opening as it fades; with the animations off, or before Android 12,
  Home is simply there.

## The stock list

Owner's list, 2026-12-22: the list was long, its rows loose, its search took too much of the screen; the canisters are the
visual help and stay as large. The flow below is approved on its mock-up (owner, 2026-12-22), the design system ruling its look.

- **A grid of canisters**, four to a phone's row, each over its short name (the maker's word left to the header over them).
- **The stocks last used lead it**, four at most (six for a digital photo's films, as in the editor's row), one film type at a time: most rolls are on one of them.
- **The makers stand in one row over the grid**: a tap leads to one, the lit one follows the scroll. They never filter.
- **The search takes no room until asked**: a magnifier in the head, whose field takes the title's place; the makers fold
  away while it is open, and × gives the title back. It reads "port400", "hp5" or "trix" as the person types them.
- **The sheet keeps its height** whatever the search leaves in it.
- **Colour or black and white is chosen here**, by two tabs of the sheet, and nowhere else in Prepare: they only browse, the
  canister tapped says the roll's type.
- **A name takes the lines it needs**, none kept empty under it; the list opens on the chosen stock, its maker lit.

## The ground, sheets and the phone's turn

- **One ground under every screen and the system's bars** (owner's call, 2026-12-17): the window is drawn edge to edge
  on the canvas #0d0d0d, the status and navigation bars transparent with no contrast scrim, every screen laid inside
  the safe area, but for the editor's photo, whose surface (or its pictures, with no surface) is the whole window: zoomed it runs under the bar and the tools,
  which have no ground of their own, the tools' foot a token off the safe area's (owner's list, 2026-12-18).
- **Upright, sheets rise from the bottom** on the tools' ground, their top corners rounded. **On its side a
  sheet comes from the right**: a full-height side sheet against the window's end edge, sliding in and back out
  horizontally (a cross-fade under reduced motion), its start corners alone rounded, its ground under the end cutout and
  the system's bars while its content keeps to the safe area, as wide as the room right of the photo (280 to 400 dp),
  never over the photo (owner's call, 2026-12-18), but Export's, which takes half the window over the photo (r29). It can be pushed closed (r30).
- **Every screen follows the phone's turn**, the rotation lock respected (`fullUser`), the activity kept across it so a Prepare or an export runs on; the turn is the system's quarter turn, no crossfade (r33). On its
  side the system's bars hide on the roll's editor and grid alike (r33) and the photo takes the whole height, the editor's bar standing as a rail beside it.

## Look

- **Flat, but for the canisters** (owner's call, 2026-12-19, r28): keys, knobs, wells, groups and veils are flat
  fills (`Caps`, `Hollow`, `veil`), no relief, lit edge or cast shadow; a pressed key lays a light veil over its face, never sinking (r31).
  The canisters keep their 3D art, the pockets their paper and its light (owner, 2026-12-22), a sticker and the prints their soft shadow.
- **The accent is ivory** (owner's call, 2026-12-24): the white of a print's border and of a pocket's label, near black words
  on it, one key a screen. The blue it replaces was the one hue foreign to film, and drew the eye before the photos.
  A notice is dark for it (2026-12-24): white, it passed for a second key.
- A switch that is on is neutral grey, never the accent (owner's calls, 2026-12-17).
- The dividers between sections stand in the middle of the tier's height (r31).

## Motion

The owner's list r30 (2026-12-19), with what later rounds changed:

- Screens change by a fade-through, the one coming growing from 0.96 as it fades in.
- A double tap springs the view about the finger (`Core::toggled`).
- An edit that draws the photo again in place (paste, resets, Undo, Redo) holds the photo as it stood until its frame is in
  (`Core::asked_frame`, `painted_frame`), then dissolves 240 ms; in the crop Miroir
  turns the photo over under its frame, like a print on the table (at once with animations off), a quarter turn turns both; the framing guides fade, lingering 300 ms after the finger.
- One ring travels between swatches; a slider dragged past an end stretches like rubber and springs back; a flicked wheel runs
  on; tabs take a sliding finger; a held switch's thumb stretches.
- Grid tiles arriving in sight fade in; a pocket pressed gives a hair; Home's head ground follows the scroll.
- **Every menu is one component** (`Popover`, `PopoverRow`; owner, 2026-12-22): grown from what it acts on, a key, a pocket or a swatch, its
  rows lighting a rounded fill (r34). A new menu goes through it.
- **Back never moves nor changes size from one screen to the next** (2026-12-24, the look's audit): the editor's 48 disc on the
  20 gutter everywhere, the export's × in its place, and a head's discs 8 apart. A disc on a sheet takes the next grey, or it
  would not show. The flat-field chosen lies in one capsule with its frame and its ×, so that × is never read as the screen's.
