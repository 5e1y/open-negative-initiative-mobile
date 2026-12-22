# Every screen

Read before touching what all screens share: the scope, the ground, a sheet, the phone's turn, a key's look, a movement.

## Scope

- **The owner's scope**: one button opens a roll (a folder, no file browser, no projects, one roll at a time);
  Prepare is full-screen steps (film type, stock and flat-field, then for black and white or a measure the window, then the progress: the
  roll's name in Back's bar, its photos in one band large in the middle, no preview; owner's list, 2026-12-19), each step's title
  in Back's bar and its step under it, no roll name, count or row label; the stock list shows each stock's canister
  under a search field; the flat-field is any file on the phone, taken in the system's picker opened at the roll's
  folder (owner's list, 2026-12-19); the editor is the photo
  nearly whole, paged by a swipe at fit, no strip (owner's list, 2026-12-18).
- **Negatives alone**, colour and black and white, a single photo also a digital one; sRGB alone.
- **Left to the desktop**: curves, the hue wheel, the saturation curve, More Colour
  Settings, Details, De-dust, projects and contact sheets.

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
- Grid tiles arriving in sight come up as prints in the developer; a pile pressed lifts; a canister settles on its pile; Home's head ground follows the scroll.
- A sheet's menu rows (`MenuRow`) sink when held and fade out of use; More's (`PopoverRow`) light a rounded fill instead (r34).

## Waits

The owner asked on 2026-12-22 that every wait be a piece of motion design and none a loading bar. They are one world, the
darkroom: each wait is the lab's own gesture for the work under way, on the roll's own photos, its pace the work's own.

| Wait | What is seen |
|---|---|
| The app opens | The desktop's mark drawn dash by dash, then opened as an iris on the first screen (`OpeningMark.kt`); never waited for past 600 ms |
| A roll opens | Its photos cross under its pile as one band, negatives until they run through a light |
| Prepare | The photos in one band under the safelight, each negative coming up behind the bath; ready, the light goes out and the positives come up; a blank sheet floats until the first |
| A photo with nothing to show yet | A blank sheet afloat in the developer, drops ringing across it, then the photo behind the bath |
| An edit under way | The bath passing over the photo itself |
| An export | The prints hung one by one on the drying line, each coming up on its paper |
| A tile | A print coming up in the developer, its lights first |
| A key, a pile | The mark, wound on; with a count its twelve dashes light in turn |

- **An object is shown as itself, or not at all** (owner, 2026-12-22, on the references of that day): a print, a sheet, a peg
  with its shade and its light, or a flat mark drawn to the point; never a coarse imitation of film.
- **No film is drawn round a scan**: a scan already shows its own edges, so a drawn frame makes edges within edges. Photos
  lie end to end.
- **No canister is drawn large**: its art is made for a pile's size.
- **Nothing is staged**: a wait shows what has truly landed, and a short one shows nothing (`DS.Motion.waitMs`).
- All of it is drawn in code, from shares read as it draws: no asset, nothing recomposed as it moves.
- With animations off each has its still form: fades in place of the bath, the sheet still over a passing light.
