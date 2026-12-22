# Every screen

Read before touching what all screens share: the scope, the ground, a sheet, the phone's turn, a key's look, a movement.

## Scope

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then for black and white or a measure the window, then the progress: the
  roll's name in Back's bar, its film strip large in the middle, no preview; owner's list, 2026-12-19), each step's title
  in Back's bar and its step under it, no roll name, count or row label; the stock list is a dense grid of canisters (below); the flat-field is any file on the phone, taken in the system's picker opened at the roll's
  folder (owner's list, 2026-12-19); the editor is the photo
  nearly whole, paged by a swipe at fit, no strip (owner's list, 2026-12-18).
- **Negatives alone**, colour and black and white, a single photo also a digital one; sRGB alone.
- **Left to the desktop**: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.

## The stock list

Owner's list, 2026-12-22: the list was long, its rows loose, its search took too much of the screen; the canisters are the
visual help and stay as large. The flow below is approved on its mock-up (owner, 2026-12-22), the design system ruling its look.

- **A grid of canisters**, four to a phone's row, each over its short name (the maker's word left to the header over them).
- **The stocks last used lead it**, four at most, one film type at a time: most rolls are on one of them.
- **The makers stand in one row over the grid**: a tap leads to one, the lit one follows the scroll. They never filter.
- **The search takes no room until asked**: a magnifier in the head, whose field takes the title's place; the makers fold
  away while it is open, and × gives the title back. It reads "port400", "hp5" or "trix" as the person types them.
- **The sheet keeps its height** whatever the search leaves in it.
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
  The canisters keep their 3D art, the pile's prints their table shadow.
- A switch that is on is neutral grey, never the accent (owner's calls, 2026-12-17).
- The dividers between sections stand in the middle of the tier's height (r31).

## Motion

The owner's list r30 (2026-12-19), with what later rounds changed:

- Screens change by a fade-through, the one coming growing from 0.96 as it fades in.
- A double tap springs the view about the finger (`Core::toggled`).
- An edit that draws the photo again in place (paste, resets, Undo, Redo) holds the photo as it stood until its frame is in
  (`Core::asked_frame`, `painted_frame`), then dissolves 240 ms; Rotate turns the print a quarter and Mirror turns it
  over (a crossfade only with animations off); the framing guides fade, lingering 300 ms after the finger.
- One ring travels between swatches; a slider dragged past an end stretches like rubber and springs back; a flicked wheel runs
  on; tabs take a sliding finger; a held switch's thumb stretches; Reposition splits into Validate and Cancel.
- Grid tiles arriving in sight fade in; a pile pressed lifts; a canister settles on its pile; Home's head ground follows the scroll.
- A sheet's menu rows (`MenuRow`) sink when held and fade out of use; More's (`PopoverRow`) light a rounded fill instead (r34).
