# The editor

Read before touching the open photo: its bar, its tools and their gestures, its loading, the film base's point.

- **Nothing is out of reach** (owner's call, 2026-12-17; laid as fixed tools since round 11): upright, one bar
  (Back, a capsule of Undo, Redo and More, then Export; Before is the long press on the photo alone), the photo centred on a stage that depends on the
  window alone, then the open control, then the effects at the screen's foot (owner's list, 2026-12-18), nothing of it
  ever moving. The parameters are one freely scrolling list of equal square swatches (84 dp, 76 compact; icon over a name of up to two lines centred in their room, never bold, every section the same grey, each on the same quiet ground, quieter than a slider's blob, that the ring alone marks when open; owner, r28, r29, r32): a tap opens
  one, the open one ringed 2 dp all round in a superellipse of 28, no fill, the name as clear of the ring below as the icon above (r27), scrolling never opens anything (owner's list, 2026-12-18), its
  slider, tabs, wheel or switch shown in a fixed zone just above the row, no name or section over it (owner's
  call, 2026-12-18 list); a choice too long for tabs is a wheel on the slider's face, turned by a drag with a tick per option or by its ‹ ›, no list (r29); a slider's keys (Auto) stand at its right (r29); from one slider to the next the blob stays put, only its value traced again from rest, never a fade, and where no blob lay it opens from its centre; a slider and a wheel (Auto, paper) share one face kept, their contents handed over on it, the drum turning in; a wheel's names are whole, at least a gap apart (owner, r33); a slider is one long squircle blob, − value + inside it (an amount filled flat from its rest, a middle one a dial ruler the finger carries, its value's tick under a fixed index; flat, the relief later, owner r27), no ↺ (owner, r24: a double tap on the track
  or the block's menu resets); a long press on an icon offers its block's menu; notices on the photo have no fade.
  The row's whole state (scroll, the open item) is fresh per roll opened (`rollKey`); work of the roll left never lands on the next (owner, 2026-12-18).
  Film nu open lays a point on the photo (photo space), dragged within its reach with the loupe over it; nothing is picked until Valider, and a set base shows Repositionner, then Valider or Annuler (owner, 2026-12-18).
  The row holds the photo's effects, led on a negative roll by the film base's pick (`Photo::has_base`), always its
  first item and set apart by a short hairline: the one roll-wide setting in it, as on the desktop (owner's call,
  2026-12-18); the roll's other settings (the engine's `Block::roll`: the Roll tab, the film's stock) are out of it for
  now, but for each channel's gain (Filtration, the photo's own: owner, 2026-12-20), and Pivoter (the straightening slider, −45° to +45°, the frame fitted to the photo as it turns, framing guides over
  the photo while a finger holds it, and a 90° key at its right; r29) and Miroir close it as
  their own group. The tiers are set apart by air alone, no rule (r29). On its side, left to right:
  a rail of keys (Back, the capsule standing, Export a round key), the photo over its open control, nothing drawn
  on it, the effects standing (owner's call, 2026-12-18). No name or section is shown over
  the control or the effects, upright or on its side (owner's list, 2026-12-18). No typed entry: − and + step one place of the shown readout (searched out from the slider's place, never a far end drawn), held they repeat
  as one undo step (owner's call, 2026-12-18 list); a slider held still turns at a quarter of its speed. A slider on notches alone (a digital photo's grain, halation,
  bloom and exposure) is the stepped slider (`ds/Steps.kt`; owner, 2026-12-20): its notches as evenly spaced dots on the blob's
  foot, the rest's ringed, the one stood on a pill; a drag walks a notch per dot's spacing with a tick, a tap lands on the dot
  under it, − and + a notch each. Undo and Redo open the effect they changed. The photo takes no
  edit: two fingers zoom and pan, a double tap goes to 100 %, a long press shows Before, a swipe down at fit leads back
  to the grid (owner, r28, r29): the photo lifted at once, going with the finger and shrinking, the bar leaving off the
  top and the tools off the foot (sideways on its side) as the grid comes, then flown from where it was let go into its
  tile, the grid's scroll keeping that tile in sight; photos change by a swipe of the photo at fit, the neighbour's tile sliding in beside it, the roll's ends a rubber band with a tick. More is a compact menu grown from its ⋯ (owner, r33): under the key upright, beside the rail on its side, the window
  dimmed lightly; rows of a glyph then words, no line anywhere (owner, r34): the photo's group and the roll's set apart by air and a
  small caption naming each, a row's press a rounded fill concentric with the card, no description under a row, one out of use greyed, its reason read aloud alone: the copy
  and paste, the open category's reset, the photo's reset, the roll's orientation and Prepare again. A hand's sweep
  through a choice is one undo step (`Core::begin_gesture` holds every command until it lifts).
- **A photo loads on its tile** (owner's calls, 2026-12-18, r29): while a photo opens in the editor (from the grid,
  from Home's pile, on a cold launch) the stage shows its tile, converted as the grid shows it, never the file's own
  unconverted picture; no grey shape, the bare canvas until one is drawn. It lies on the very rect the render will
  land on (`Core::placed`, read before the open), zoomed too, then dissolves over the render as the desktop's canvas
  does (240 ms, linear, a cut under reduced motion); a print flown from Home turns into it as it leaves (150 ms).
  While a finger swipes the photo (owner's list, 2026-12-18) it keeps its last render, never its tile, and the
  stage itself moves with the finger, no copy of it awaited (2026-12-19: the surface follows its view's place frame by
  frame), the neighbour's best picture sliding in beside it past the gap; one recogniser owns the stage (pinch, double tap, hold for Before
  from any point, swipe); swipes chain at any speed while an open is pending, the neighbour held until its own
  tile or ask lands, never the bare plate; only the photo landed on is opened (settings, RAW, render): an open or
  place read queued for a photo left never starts, and one ending late lands nothing, never moving the strip or stage.
- **The Flat-Field block is on the phone** (owner's call, 2026-12-18): its amount, temperature and tint are laid in
  the tools, idle with their reason and "Prepare again" until the roll's Prepare lays a mask.
- **The tools are laid by the engine**: `Core::panel` lists the blocks and controls `oni_params` lays on the open
  photo; the phone draws them and sends each gesture back as a command. No parameter is named in Kotlin.
