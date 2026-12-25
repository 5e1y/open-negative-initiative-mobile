# Prepare, the conversion and single photos

Read before touching how a roll or a photo standing alone is laid: Prepare, Conversion. How the engine lays them is in its repository, `docs/decisions/rolls-and-files.md`.

## A roll

- **A colour roll is prepared as single images** (owner's call, 2026-12-19): every new roll and every Prepare of a colour
  negative ends on its film step, PREPARE laying every photo on the generic C-41 film in the camera's own channels,
  no window and no photo read (`Core::prepare_generic`), or on its stock's own data sheet where the stock's file says so
  (Portra 800, Gold 200: owner's call, 2026-12-20), the base picked in the editor as before; black and white keeps
  the window. Its black is looked for on six photos meanwhile, a second or more: as a measured roll, it holds the engine, runs on behind Home, and Stop ends it.
- **Prepare's first step is the roll's own pocket** (approved on its mock-up by the owner, 2026-12-22: extreme simplicity, no
  information added): its negatives standing out of it, three canisters under it and All, which opens the stock list, and one
  key. No title, no explanation, no film type to choose; the flat-field is two words at the head's end, « Lumière seule ».
- **The frame's format can be said there, and never has to be** (asked by the owner, 2026-12-24, to help the window be
  found): on cards of the canisters' own size (`FilmStepStyle.card`), in a row that slides past the edge and ends on no key
  to a list (owner, 2026-12-24): Auto, 24×36, half frame, 6×4.5, 6×6, 6×7, 6×9, panoramic. Each is a piece of its own film
  at its true proportions, perforated in 35 mm and not in 120, two frames for the half, grey once a black-and-white film is
  chosen; the edge of a fifth card shows upright, so the row is seen to slide. A digital roll shows none. Auto first and
  chosen at rest is a proposal, not yet judged: a new roll starts on it, never on the last roll's. The format is kept in the
  roll's record, shown again when it is prepared again, and told to the engine as the roll opens and as it changes
  (`Core::set_format`); once changed, the window found on the scans comes before the one laid for the former format.
- **A film chosen is stuck on the pocket**: its canister flies from the row onto the paper, and the film's colours spread from
  where it lands. A roll never given a film stands in bare paper, here and on Home, and the film offered lands by itself.
- **The way in says where the roll comes from** (owner, 2026-12-22): picked in the system's folders, its pocket rises empty and
  the photos fall in one by one, each as its file is read; opened from Home, its pocket comes from its place there. Once a
  roll: a turn of the phone never plays it again, and a key pressed during it is kept.
- **The roll is decoded while its film is chosen** (owner's ask, 2026-12-23: prepared again, a roll made him wait three times): once
  the pocket has its photos, the engine reads the whole roll behind the step (`Core::prepare_ahead`), so what follows finds it
  read; leaving the step lets it go on. The roll held open is prepared again from Home with nothing opened again
  (`RollModel.openRoll`), and a colour roll reads no photo for a window it has not.
- **The way to the window takes the front photo out of the pocket** and lays it where it is measured; Back runs it the other way.
- **Prepare is seen on the roll's own grid, one photo at a time** (owner's call, 2026-12-22): the grid fills with the negatives as
  the files hold them, then each turns positive in its place, in turn, once it is really laid; its step and how far it goes (« Point noir · 3 sur 6 », then
  Conversion) stand under the roll's name on one small line, and the photos the black is looked for on wear the mark until read. It ends on the grid it already stands on, then opens the first photo when its base is to be picked. No end screen.
  A tap while the photos turn ends the wait and is answered: the photo under the finger opens, off that grid (`RollModel.tapped`).
- **A roll is converted photo by photo first, its black alone shared** (owner's call, 2026-12-23): the accuracy card then offers to
  read them together, once the base is answered and only as a hand opens the Conversion's swatch, never as a photo opens nor on the
  next one swiped to. Dismiss leaves it for that roll; Begin reads the roll there and then, and every photo takes its
  proportions, still reaching its own light: the base, the conversion and every edit stay (`Core::measure_roll`), one undo step.
- **A chain over the conversions says what the photo stands on** (owner's call, 2026-12-23, `Tie`): whole, its roll's reading; a tap parts
  it, that photo alone on its own again, and another ties it back (`Core::set_linked`). A plus on it, the roll was never read together:
  a tap reads it, so the offer dismissed stays within reach. It is a tool's round key beside the pipette, there while the
  Conversion is open; on its side the phone lays it at the head of the swatches.
- **A measure asked from the editor opens no screen** (owner's ask, 2026-12-23: every photo was decoded once, so it is instant): each photo
  was measured in its own window as it was first drawn, so the key answers at once; one not drawn yet is read then, the card giving its
  place to the count of the photos read.
  The window stays in the editor, photo by photo (Cadre de mesure): moved on a measured roll, the whole roll follows.
- **The window a roll is measured in is proposed from its own photos** (`Core::found_window`, owner's call, 2026-12-22): the roll's last one first,
  else the one found on its scans, else the last roll's, else the whole frame; Reset goes back to the found one. It is laid on the photo's edges and read 8 % inside them on each side (owner's ask,
  2026-12-24), the engine's margin, shown by a fainter line inside the window (`WindowStyle.margin`, `readInk`). A window an older build
  kept comes back widened, so it reads the same film (`WindowMemory.parse`). A photo of a film opens with
  its own already found, single or in a roll.

## The colour settings that lead the row

- **Conversion**, beside the film base, on a roll as on a single photo (owner's call, 2026-12-23, `Core::set_whites`): Redressé, where a
  new photo rests (owner's call, 2026-12-24), Deux camps, Trois regards, Grand jury, four readings of the photo itself, or Extrémités,
  each colour on its own extremes. A roll's photos share the choice, each answering at once. The engine lists what it offers
  (`Photo.conversions`): Pellicule, the film's own proportions, only to a photo already standing on it, and to black and white.
- **The conversions are swatches, the open photo in each** (owner's ask, 2026-12-23: simpler than the wheel, which cut their names): a row in
  the open control's place, like the digital films' (`ui/SwatchRow.kt`), the check at its end. Each shows the photo as that conversion
  would lay it (`Core::whites_picture`), its edits included, its whole name on it (`editor.md`, 2026-12-25). All stand in view side by side, scrolling only where
  that would make them too thin. A tap lights one at once; what is drawn stays until its next picture lands, asked again after an edit or an undo.
- **No matrix, and no switch for one** (owner's call, 2026-12-23): a negative is read in its camera's own channels, so each body
  keeps its own rendering, the generic film's proportions set there. A roll or a photo laid through the matrix before comes off it as
  it is read, its base kept where the film is. A digital photo alone goes through its camera's, which its films need.
- **Étirement** (red, green, blue), a photo's own block, narrows or widens a
  channel's window from the anchored black, the hand's own tuning; a pick or a conversion chosen again keeps it.

## Scans of several photos

- **A strip, a sheet of strips or two half frames on one scan are parted into their photos** (owner's call, 2026-12-24, on a mock-up; `ui/SplitScreen.kt`,
  `roll/Splits.kt`). The scans are looked at as a roll or photos come in, before the film is laid; a roll of ordinary scans sees nothing of it.
- **The scans are shown already parted**: one after the other the film goes dark, its photos light up and the key counts them; a touch ends it. One key
  separates them, the word under it keeps the scans whole; on the key the photos fly to the grid they will lie in.
- **A scan touched comes up close** (`ui/SplitNear.kt`): four grips on the photo in the middle, the next a swipe or a tap away, one taken out or put back, one added by a
  tap on bare film, the scan kept whole. A side stops at the photo beside it. No word explains any of it.
- **A scan is asked about once.** Parted or left whole, the roll's first step then shows « Découpage », and a photo's menu parts its scan by hand, strip found or not.
- **No scan is ever written**: the engine keeps each photo in a small file beside the sidecars (its own `docs/decisions/rolls-and-files.md`).

## Single photos

- **Single photos** (owner's call, 2026-12-20) are added from either of Home's spaces (`home-and-grid.md`), whose key
  raises ONI's chooser of folders, several photos at once, each read in place through all-files access; one a cloud alone
  holds has no file to show there.
- **A folder of the app's own holds their list and sidecars** (`RollModel.apart`), never beside the photo (`Core::open_photos`):
  how they are stored, never shown as a roll. A photo on a card taken out keeps its place on the list, unseen until it is back.
- **Each is laid as its picture reads**: a negative, colour or black and white, on its own
  generic film, a colour picture under no orange mask a digital photo shot on the neutral film (owner, 2026-12-20: the
  digital pipe), its Film block's effects in the row.
- **No Prepare, and nothing to measure**: the accuracy card says Améliorer la précision grâce au rouleau instead and opens the choice of other photos (`ui/Gather.kt`, `Core::readable_together`, `Core::read_together`, owner's call, 2026-12-20): each keeps its own base and conversion on the lights of them all.
- **Its row leads with Type de photo**, the photo under each of the three types (`editor.md`, 2026-12-25), one misread read again at a tap (`Core::set_film`; owner, 2026-12-20), then
  the base (a negative's), then, after the conversion, **Pellicule**, a sheet of the type's tabs (Couleur, N&B, Numérique: `Core::set_film`, a
  photo misread read again) over that type's stock list (`screens.md`; `Core::set_stock`, the base kept; a digital photo's films in a row of their own, `editor.md`), opened by itself once the base
  is picked.
