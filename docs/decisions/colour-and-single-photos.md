# Prepare, the colour profiles and single photos

Read before touching how a roll or a photo standing alone is laid: Prepare, the generic film, Colour profile, the widths, the camera's matrix.

- **A colour roll is prepared as single images** (owner's call, 2026-12-19): every new roll and every Prepare of a colour
  negative ends on its film step, PREPARE laying every photo on the generic C-41 film through the camera's colour matrix,
  no window and no photo read (`Core::prepare_generic`), or on its stock's own data sheet where the stock's file says so
  (Portra 800, Gold 200: owner's call, 2026-12-20), the base picked in the editor as before; black and white keeps
  the window. Once the base is answered, a card at the photo's foot offers to enhance colour accuracy across the roll:
  Dismiss leaves it for that roll, Begin opens Prepare on its window and measures the roll as before. The row's Colour
  profile, beside the film base and roll-wide as it, switches Generic C-41 (Data sheet on such a stock), Measured on the
  roll and Black only (owner's call, 2026-12-20: the picked black, no curve of any film, one span on every channel),
  each keeping its own pick (`Core::set_colour_profile`); Measured on a roll never measured opens that window. A single
  photo has the row too, without Measured. A single photo's Largeur de fenêtre (`Core::set_span_method`, owner's call, 2026-12-20) places its whites on the film's proportions fitted to its longest channel (Pellicule, the first pick's own) or each on its own extreme (Extrémités); a roll's frames share one reference, which its measure fits: the window step's two tabs (Pellicule, Extrémités) say how (`Core::prepare`'s width method, `RollModel.widthMethod`). On a single photo the accuracy card says Améliorer la précision grâce au rouleau and opens the choice of other photos (`ui/Gather.kt`, `Core::widths_ready`, `Core::improve_widths`, owner's call, 2026-12-20): each keeps its own reference, only its widths are those most of the chosen photos end at. Beside it, on a RAW laid with no frame read, the camera's matrix on or off (`Core::set_camera_matrix`, owner's call, 2026-12-20): the other decode asks the film base again. Étirement (red, green, blue), a photo's own block, narrows or widens a
  channel's window from the anchored black, the hand's way to tune Black only; a pick again keeps it.
- **Single photos** (owner's call, 2026-12-20): Home's foot holds Open a roll (the blue key) and Open photos, which
  asks Gallery (the system's photo picker) or Files (several documents), several photos at once, each read in place
  through all-files access (`photoPathOf`), one a cloud alone holds said to be downloaded first. They gather in one
  pile, "Photos seules", a folder of the app's own (`RollModel.apart`) holding their list and sidecars, never beside
  the photo (`Core::open_photos`); each is laid as its picture reads: a negative, colour or black and white, on its own
  generic film, a colour picture under no orange mask a digital photo shot on the neutral film (owner, 2026-12-20: the
  digital pipe), its Film block's effects in the row; no Prepare and no offer to measure. Its row leads with
  Type de photo, the three types in tabs, a photo misread read again at a tap (`Core::set_film`; owner, 2026-12-20), then
  the base (a negative's), then Pellicule, a sheet of the type's tabs (Couleur, N&B, Numérique: `Core::set_film`, a
  photo misread read again) over that type's stocks (`Core::set_stock`, the base kept), opened by itself once the base
  is picked.
