# Every screen

Read before touching what all screens share: the scope, the ground, a sheet, the phone's turn, a key's look, a movement.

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
- **Owner's calls, 2026-12-17**: a folder holding several rolls opens the system's picker inside it, no in-app list; a
  roll card to share comes later; a switch that is on is neutral grey, never the accent; a cold launch lands on the
  last photo of the last roll, and Back leads to its grid.
- **One ground under every screen and the system's bars** (owner's call, 2026-12-17): the window is drawn edge to edge
  on the canvas #0d0d0d, the status and navigation bars transparent with no contrast scrim, every screen laid inside
  the safe area, but for the editor's photo, whose surface (or its pictures, with no surface) is the whole window: zoomed it runs under the bar and the tools,
  which have no ground of their own, the tools' foot a token off the safe area's (owner's list, 2026-12-18); upright, sheets rise from the bottom on the tools' ground, their top corners rounded. On its side a
  sheet comes from the right: a full-height side sheet against the window's end edge, sliding in and back out
  horizontally (a cross-fade under reduced motion), its start corners alone rounded, its ground under the end cutout and
  the system's bars while its content keeps to the safe area, as wide as the room right of the photo (280 to 400 dp),
  never over the photo (owner's call, 2026-12-18), but Export's, which takes half the window over the photo (r29). Screens change by a fade-through.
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
