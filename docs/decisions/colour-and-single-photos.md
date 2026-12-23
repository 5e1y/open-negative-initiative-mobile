# Prepare, the conversion and single photos

Read before touching how a roll or a photo standing alone is laid: Prepare, Conversion. How the engine lays them is in its repository, `docs/decisions/rolls-and-files.md`.

## A roll

- **A colour roll is prepared as single images** (owner's call, 2026-12-19): every new roll and every Prepare of a colour
  negative ends on its film step, PREPARE laying every photo on the generic C-41 film in the camera's own channels,
  no window and no photo read (`Core::prepare_generic`), or on its stock's own data sheet where the stock's file says so
  (Portra 800, Gold 200: owner's call, 2026-12-20), the base picked in the editor as before; black and white keeps
  the window.
- **Prepare's first step is the roll's own pocket** (approved on its mock-up by the owner, 2026-12-22: extreme simplicity, no
  information added): its negatives standing out of it, three canisters under it and All, which opens the stock list, and one
  key. No title, no explanation, no film type to choose; the flat-field is one word at the head's end.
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
  the files hold them, then each turns positive in its place, in turn, once it is really laid; the photo in hand and its step (Measuring, Writing, Converting)
  stand under the roll's name, on the export's own line, small. It ends on the grid it already stands on, then opens the first photo when its base is to be picked. No end screen.
  A tap while the photos turn ends the wait and is answered: the photo under the finger opens, off that grid (`RollModel.tapped`).
- **The accuracy card**: once the base is answered, and only as a hand opens the Conversion's swatch, never as a photo opens nor on the next
  one swiped to (owner's call, 2026-12-23), a card at the photo's foot offers to enhance colour accuracy across the roll:
  Dismiss leaves it for that roll, Begin measures it there and then. The measure lays every photo's lights and changes nothing
  else: the base, the conversion and every edit stay (`Core::measure_roll`), one undo step.
- **A measure asked from the editor opens no screen** (owner's ask, 2026-12-23: every photo was decoded once, so it is instant): each photo
  was measured in its own window as it was first drawn, so the key answers at once; one not drawn yet is read then, the key at work.
  The window stays in the editor, photo by photo (Cadre de mesure): moved on a measured roll, the whole roll follows.
- **The window a roll is measured in is proposed from its own photos** (`Core::found_window`, owner's call, 2026-12-22): the roll's last one first,
  else the one found on its scans, else the last roll's, else the default; Reset goes back to the found one. A photo of a film opens with
  its own already found, single or in a roll.

## The colour settings that lead the row

- **Conversion**, beside the film base, two tabs on a roll as on a single photo (owner's call, 2026-12-22, `Core::set_whites`):
  Pellicule, the film's own proportions, or Extrémités, each colour on its own extremes. A roll's photos share the choice.
  Extrémités on a roll never measured measures it, no screen between; once measured, either tab answers at once.
  Never a third tab, nor a second row for the same question.
- **No matrix, and no switch for one** (owner's call, 2026-12-23): a negative is read in its camera's own channels, so each body
  keeps its own rendering, the generic film's proportions set there. A roll or a photo laid through the matrix before comes off it as
  it is read, its base kept where the film is. A digital photo alone goes through its camera's, which its films need.
- **Étirement** (red, green, blue), a photo's own block, narrows or widens a
  channel's window from the anchored black, the hand's own tuning; a pick or a conversion chosen again keeps it.

## Single photos

- **Single photos** (owner's call, 2026-12-20) are added from either of Home's spaces (`home-and-grid.md`), whose key
  asks Gallery (the system's photo picker) or Files (several documents), several photos at once, each read in place
  through all-files access (`photoPathOf`), one a cloud alone holds said to be downloaded first.
- **A folder of the app's own holds their list and sidecars** (`RollModel.apart`), never beside the photo (`Core::open_photos`):
  how they are stored, never shown as a roll. A photo on a card taken out keeps its place on the list, unseen until it is back.
- **Each is laid as its picture reads**: a negative, colour or black and white, on its own
  generic film, a colour picture under no orange mask a digital photo shot on the neutral film (owner, 2026-12-20: the
  digital pipe), its Film block's effects in the row.
- **No Prepare, and nothing to measure**: the accuracy card says Améliorer la précision grâce au rouleau instead and opens the choice of other photos (`ui/Gather.kt`, `Core::readable_together`, `Core::read_together`, owner's call, 2026-12-20): each keeps its own base and conversion on the lights of them all.
- **Its row leads with Type de photo**, the three types in tabs, a photo misread read again at a tap (`Core::set_film`; owner, 2026-12-20), then
  the base (a negative's), then, after the conversion, **Pellicule**, a sheet of the type's tabs (Couleur, N&B, Numérique: `Core::set_film`, a
  photo misread read again) over that type's stock list (`screens.md`; `Core::set_stock`, the base kept; a digital photo's films in a row of their own, `editor.md`), opened by itself once the base
  is picked.
