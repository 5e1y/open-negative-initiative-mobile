# The editor

Read before touching the open photo: its bar, its tools and their gestures, its loading, the film base's point.

## How it is laid

- **Nothing is out of reach** (owner's call, 2026-12-17; laid as fixed tools since round 11): upright, one bar
  (Back, a capsule of Undo, Redo and More, then Export; Before is the long press on the photo alone), the photo centred on a stage that depends on the
  window alone, then the tools on the photo (owner's call, 2026-12-22) and one tier at the screen's foot (owner's call, 2026-12-23): the effects, or the open one in their place
  (`ui/Deck.kt`, below). The bar, the tools on the photo and the tier's foot never move; the photo gives way to the square of the colours alone, the tier's one taller face, over which the tools on the photo step aside.
  All is set apart by air alone, no rule (r29).
- **On its side**, left to right: a rail of keys (Back, the capsule standing, Export a round key), the photo over its open
  control, nothing drawn on it, the effects standing (owner's call, 2026-12-18). The width has room for both, so the control keeps its row under
  the photo, the tools on the photo in one line at its right (owner's call, 2026-12-24: at the head of the effects they took half the column).
  That row spans the room between the rail and the effects, whatever the photo's shape, so nothing in it moves from photo to photo; on a short
  one the control keeps its least and the tools scroll; the square alone takes the effects' column, with its keys and Back, and once put away its keys turn under the photo.
- **No section is shown over the control or the effects**, upright or on its side (owner's list, 2026-12-18); upright, the open face says its own name.
- **The tools are laid by the engine**: `Core::panel` lists the blocks and controls `oni_params` lays on the open
  photo; the phone draws them and sends each gesture back as a command. No parameter is named in Kotlin.
- **More is a compact menu grown from its ⋯** (owner, r33): under the key upright, beside the rail on its side, the window
  dimmed lightly; rows of a glyph then words, no line anywhere (owner, r34): the photo's group and the roll's set apart by air and a
  small caption naming each, a row's press a rounded fill concentric with the card, no description under a row, one out of use greyed, its reason read aloud alone: the copy
  and paste, the open category's reset, the photo's reset, the roll's orientation and Prepare again.
- Notices on the photo have no fade.
- **What a touch just did is said aside** (owner's call, 2026-12-23): undone, redone, back at rest, pasted, the black laid, a brief word at the photo's head
  (`RollModel.did`, 1.2 s, longer when the system asks), with no key, the bar's Undo taking it back, and the finger's swipe
  passing through it. A failure, or a notice offering a way of its own, keeps the notice at the foot.
- **A copied look is a key** (owner's call, 2026-12-23, "vraiment magnifique"): the photo copied flies into a small disc beside the tools
  (`ui/HeldLook.kt`). On every other photo a tap lays its look; once laid the key goes, and comes back if that photo is
  edited or a step is undone. On the photo it came from a cross lets the look go. More keeps its rows, the whole roll's paste alone there.

## The tools on the photo

- **A small bar of tools stands just over the open control**, within the thumb's reach (owner's call, 2026-12-22), a row of small round
  keys, a glyph alone in each, its name read aloud (owner's call, 2026-12-22), in place of the air that set the photo apart; on its side they
  stand right of the open control, under the photo (owner's call, 2026-12-24). It holds what is laid on the photo rather than on a value, each key
  lit while its tool is up, a second tap putting it down; more tools may join it. Its height stands where a photo offers none.
- **Poser le noir** (`Effect.Base`), where the film has a base: the point lies on the photo at once and its key shows or hides it. Let go, it
  applies and the tool closes by itself, one undo step (owner's call, 2026-12-23: a black is seldom laid wrong). Its row in the tier says how. Done
  lays it where it stands, for a point that already stands well (owner's call, 2026-12-23), the tool's own key or the phone's back leaving the black as it was; its why, and Passer while
  the roll's base is asked, stand beside in Done's shape. It is no swatch any more.
  "Point noir" is the name of an engine's slider, so the tool is named for what it does.
- **Cadre de mesure** (`Effect.Frame`), where the photo is measured in a window (`Photo::window`): the window shown over the photo, the film it leaves out veiled under slanted stripes
  (owner's call, 2026-12-22), a fainter line inside it round what is read, 8 % in on each side (owner's ask, 2026-12-24),
  its row saying what is read in it with Réinitialiser, back to the picture ONI found on the scan. It stays shown from one swatch and one photo to the next.
  A swipe always turns the photo, wherever it starts (owner's call, 2026-12-23: a side moved by mistake as the photo was turned): a finger
  rested a moment on a side or a corner (`WindowStyle.restMs`) takes it, the tick saying so, and a drag straight across the top or the foot takes it at once,
  since no page turns that way. It is laid as the finger lifts, one undo step. It goes while the black's point, Before, a turn or the crop has the photo.

- **Poussières et rayures** (`Effect.Dust`; in a key as the black's point, the owner's ask, 2026-12-24), on any scan, never on a digital
  photo. Rethought whole at the owner's ask (« avec chargement, et une ux plus intuitive », 2026-12-25), on a mock-up tried twice: **nothing goes
  without the hand's word**, and that word is one ivory key at the row's right, « Retirer » over how many, in Done's own place
  (« Go version a droite »; the version that cleaned by itself is refused).
  - **The search is seen**: the tools' keys fold into one that says « Lecture », then « Recherche », its share on the mark's ring, while a light
    crosses the photo as far as the engine has read (`Core::dust_search`) and each defect is ringed and falls in the row as it is found.
  - **Each defect is seen close** in a tile of its own (`ui/DustRow.kt`): at the screen's size a speck is two pixels, lost under its ring. A tap
    on the tile flies to it, a second one comes back; its check leaves it out, or, once the rest is gone, gives it back.
  - **The key at the right is one, whatever it does** (`ui/DustKey.kt`): a cross while it searches, « Retirer », then Done. The rings close
    one after the other as each patch is seen, counted, then « 5 poussières retirées ». While it asks, Export gives up its ivory, and
    the checks are light grey: one ivory a screen.
  - **A tap or a stroke acts at once**, with no key: on a found defect it goes; on a speck the search left out, a bubble shows it, then shows it gone,
    and flies to the row (`ui/DustBubble.kt`); where nothing stands it says « Rien à retirer ici » and heals nothing. A stroke has a loupe over the finger.
  - A finger held shows Before with every ring. While it searches or takes away, the photo is only paged, framed and seen before.
  - One finger is the tool's, two frame the photo, and at fit a quick swipe along still turns it. The tool stays up from photo to photo,
    each one searched as it opens. Put down, its key wears the dot of a photo corrected.
  - What is taken away together is one undo step; each tap or stroke is its own.
  - No Sensitivity and no brush size: the search keeps what stands alone (`rolls-and-files.md` in the engine's notes), a tap finds the
    rest, and the brush keeps its size on the screen, so a zoom makes it finer.
  - Without movement the light is not drawn, rings and tiles fade, and the photo is framed on the defect at once.

- **Labo** (`Effect.Lab`; the owner's ask, 2026-12-24), a flask among the keys on any negative standing on its bare film: eight ways of
  drawing a picture out of a ruined one, none tied to a defect, so they are **letters, A to H, and nothing else** (his call: one is never sure a
  fogged negative suits "Fogged"). `ui/VariantRow.kt`: the open photo in each swatch as that letter draws it, after Aucune, the photo's own
  conversion; a tap lays one, a tap on the one laid opens its amount in the row's place, Done or Back leading out one step at a time.
  - The flask is marked while a letter is laid, as nothing in the row says it. It stays up from photo to photo, on its letters.
  - One letter at a time; it travels in a copied look. A black and white film is offered F and H, its layers being one.
  - The engine marks the block (`Block.laboratory`): the app names neither the choice nor its amount.

- **Recadrer** (`Effect.Crop`; the owner's ask, 2026-12-27), a key among the tools on every photo, a digital photo's beside its films' makers. The
  photo stands whole under an upright frame, faint outside it (`ui/CropView.kt`, `roll/Cropping.kt`, the engine's `Core::cropping`).
  - **The film round a digital photo is no part of its crop** (his call): while the tool is up the photo is shown bare, without its Bords; once
    laid they come back round the new frame.
  - **The frame fills the stage and the photo moves under it.** A finger carries the photo, two frame it, a side or a corner is drawn from wherever
    the finger is, the photo standing still meanwhile; let go, the frame glides to fill the stage again. A handle held past the frame's room has the photo
    recede, so a small frame grows to the whole photo in one drag. Well inside the frame a finger is always the photo's.
  - **The formats stand over the angle**: Libre, Original, 1:1, 7:6, 5:4, 4:3, 3:2, 16:9, each with its shape. The one held, tapped again, stands the
    other way up. No frame ever holds what the photo has not: it shrinks as the photo leans and grows back as it straightens.
  - **Pivoter is folded into it**: the angle on the slider in the row's place, −45° to +45°, a fine grid over the thirds while a finger turns it, and the
    quarter turn beside it, which turns the photo and its frame together.
  - **Miroir is folded into it too** (his call, 2027-01-01), a key beside the quarter turn, ringed while the photo stands mirrored: the photo turns
    over under its frame like a print on the table, its angle and its frame with it, laid in the tool's one step.
  - **The check lays all of it, one undo step** (« Recadrage »); opening another setting does too. The phone's back and the bar's leave the photo as it
    was. The rest of the bar stands aside meanwhile, a frame still in hand being nothing to undo or export.
  - Nothing goes to the engine under the hand: the picture is one, drawn whole once and sharper when magnified, so the frame follows the
    finger at the screen's own pace. It comes over the engine's photo where that lies, and goes back onto the new frame's own first image.
  - Without movement nothing glides or turns: each place is taken at once, the picture coming and going by a fade.

## One tier

Owner's calls, 2026-12-23: the open control always standing over the effects took the photo's height, a square most of all.

- **The effects' row opens each effect where it stands**: the swatch tapped grows into its control's face at the row's own
  height, its neighbours parting from it and fading, and Done, a check at the
  row's right (owner's call, 2026-12-24, over a back arrow at its left), folds the face into its swatch again. It keeps that corner whatever
  is open. The phone's own back does the same. The photo keeps the height the second tier took, and does not move for a slider or a wheel.
- **The row is hidden while an effect is open** ("Cachée", chosen over a row kept small under the control).
- **The face says its effect's name over its value**, the ringed swatch that said it being gone.
- A photo opens on the row; an undo, the film base asked and a digital photo's films open their own face.
- With reduced motion the row and the face give way to one another by a fade, nothing growing.

## The square of the colours

Owner's calls, 2026-12-23: Temperature and Tint in one square, in place of three effects (the balance's keys, Temperature, Tint).

- **`Control::Field`, one swatch, Couleur** (`ds/Field.kt`, the engine's `panel/field.rs`): temperature across, tint up. The two
  values stay two values in the engine and the sidecar, each with its readout at the square's head.
- **The keys stand beside it and lie on it as points** (`Core::field_places`), each tied to the one it departs from: As shot at the middle, Neutral where
  the photo's own light was read. Two columns at its right, Done the last, so the thumb reaches all.
- **A tap lays the point there; a drag moves it from wherever the finger is**, so the finger never hides it; held still first, it turns at
  a quarter of the travel; a double tap goes back to rest. Let go on a key's point, the key itself is laid. Each is one undo step.
- **Its scale is finer about the middle**, where an ordinary photo's corrections lie, its rulers' ticks saying so.
- **Its ground shows where each way leads**, a fixed picture of the two values, never read from the photo.
- The square never grows with the type: its words and its keys' stop at what it holds.

## The row of effects

- **One freely scrolling list of equal square swatches** (84 dp, 76 compact; icon over a name of up to two lines centred in their room, never bold, every section the same grey, each on the same quiet ground, quieter than a slider's blob, that the ring alone marks when open; owner, r28, r29, r32): a tap opens
  one, the open one ringed 2 dp all round in a superellipse of 28, no fill, the name as clear of the ring below as the icon above (r27), scrolling never opens anything (owner's list, 2026-12-18), its
  slider, wheel or row of looks to try (the films, the conversions, the choices below) taking the row's own place (above), or, on its side, the row under the photo. A long press on an icon grows its block's menu
  from it: the block's name, then More's own row putting it back on its prepared settings.
- **A glyph is simple and each setting has its own** (owner, 2026-12-22): Trinil's where it holds one, else drawn on its grid
  and to its spacing (`ds/README.md`), serious with a little wit where the setting invites it (the secret sauce is a cauldron
  being stirred, the paper a print hung to dry), never a style of its own. The black and the white point are the two ends of a
  curve, a pipette aims at the same ring, a lift moves that ring; Exposure is the camera's plus and minus, so the sun is the
  highlights' and the moon the shadows'. A colour carries its letter: inks in a drop (C, M, J), lights in a disc (R, V, B), the
  letter the phone's language reads. A dot is never a bare point, which vanishes small, but a ring closed on itself.
- **The row is the owner's short list** (his call, 2027-01-01, on a trial page, 26 settings against 12): Couleur, Saturation, Sauce couleurs;
  Exposition, Contraste, Hyper-Tone, Hautes lumières with Auto beside it, Ombres; Papier, Sauce secrète, Noir relevé; Vignetage. Point blanc and
  Point noir stand on a black and white photo alone, Hautes lumières and Ombres taking their place on a colour one. Blanc abaissé, the
  vignette's reach, Chrome and each channel's gain and stretch are left to the desktop, perhaps for advanced settings later (owner).
- **Nothing left out acts unseen**: a photo that carries one of them off its rest has it back in the row, until it is put at rest (the
  engine's `panel/aside.rs`).
- **The vignette is one effect, its shape a key beside its slider**, Cercle, ringed while it is on (`Key`, as Auto is).
- **Sauce couleurs and Teintes resserrées close the Colour section**, after Saturation, both at 100 % on every paper but ONI Default and
  ONI Flat, at 0 there, one converted before included (owner's call, 2027-01-02, after 0 everywhere the day before): an unmoved one
  follows the paper picked, a moved one stays. Colour compression leaves the row unless the paper or the photo holds one.
- **Hyper-Tone stands in Lumière, beside Contraste** (owner's call, 2027-01-01; his ask and dose, 2026-12-30, on a trial page of nine real scans): one
  slider, 0 to 100 %, lifting the dark places and holding the light ones by the light around them. It rests
  at 0 on every photo (owner's call, 2026-12-30), 50 % being the owner's dose. Its glyph is the two ends drawn toward the middle.
- **What leads it is set apart by a short hairline**, in this order: a single photo's Type de photo, the Conversion, a single photo's Largeur de fenêtre and Pellicule
  (owner's calls, 2026-12-18 and 20: `colour-and-single-photos.md`). The film base and the conversion are roll-wide, as on the
  desktop; the roll's other settings (the engine's `Block::roll`: the Roll tab, a roll's stock) are out of it for
  now.
- **The photo's geometry is no part of it**: its angle, its quarter turn and its mirror are the crop's (above).
- **The Flat-Field block is on the phone** (owner's call, 2026-12-18): its amount, temperature and tint are laid in
  the tools, idle with their reason and "Prepare again" until the roll's Prepare lays a mask.
- The row's whole state (scroll, the open item) is fresh per roll opened (`rollKey`); work of the roll left never lands on the next (owner, 2026-12-18).

## The films of a digital photo

Owner's call, 2026-12-22: trying a film's look opened the panel each time.

- **Pellicule open on a digital photo lays its films in a row of swatches** in place of the effects' (`ui/FilmRow.kt`), the same
  square, ring and dividers, in the open control's place, Done at their right, so nothing moves. A tap lays the film at once and the
  row stays; the ring goes with the finger, before the engine answers (`RollModel.stockLit`), and of quick taps the latest alone waits.
  While it is on the screen the engine makes the two films each side of the photo's own ahead (`Core::films_shown`), so the next tap lands at once.
- **A digital photo opens on its films** (2026-12-22: the owner looked for the row and saw none, the photo opening on the
  last setting used with Pellicule scrolled away): Pellicule is open until a hand takes another effect, which then stays from photo to
  photo while the photos are open. A photo turned digital by its Type goes to its films too (`ui/Tools.kt`, `leading`).
- **A digital photo of a roll laid on the desktop** has them as a single one does (`RollModel.takesStock`), without the Type.
- **The next film is always in sight**: a pick near an edge brings the row on by a share of its neighbour.
- **It opens on the six films used last** (owner's call, 2026-12-30), Récentes first of the names over it, the makers' runs unchanged after them and
  each film still under its own. Every photo and every opening starts there, a new photo's neutral film further on. What is in sight never
  moves under a pick: the six are read again as the hand goes back to them. The chosen film is ringed at both its places.
- **The makers stand over it**, in the tools' bar, where a digital photo has its crop alone: 77 films are long to scroll. The lens at their
  end opens the whole list and its search; on its side the lens alone leads the row.
- A negative keeps its value row and the panel: its stock is what it was shot on, not a look to try.

## A choice is seen on the photo

Owner's call, 2026-12-25 (« Go aperçus ! », of five tracks tried on a page): the tabs, the paper's wheel and Miroir's switch looked ill kept.

- **Type de photo, Papier and the laboratory's recipes are each a row of swatches** (`ui/VariantRow.kt`), the
  Conversion's own: the open photo as each choice would leave it. A tap lays it, the row stays, Done folds it.
- **The engine draws every picture** (`Core::film_picture`, `choice_picture`), the chosen one first, then outward from it. A type read
  another way decodes the file again, the slowest: its swatch shows the wait's mark meanwhile, and lays the same at a tap.
- **The photo fills its swatch, its name on it over a light veil** (owner's call, the same day, the picture over its name on a grey ground being
  refused), the Conversion's row with them: `ConversionSwatch` is the one face of all. The veil rises from the foot to just over the name, no
  further, so the colours above are the photo's own; a close dark about the letters keeps 4.5:1 on a white photo where the veil alone would
  have to be heavy. The chosen photo draws in from its ring, the dark between them, so the ring is seen on any picture.
- **Bords is seen at the photo's corner** (asked by the owner, 2026-12-27): a digital photo alone, shown bare, in its film, on a home scan's white, or in
  both. The engine lays it (its `digital-photos-on-film.md`); what it adds lies round the photo, which a swatch covering itself would cut
  off, so these four are drawn from the top left corner, 2.8 times closer, and asked twice as large.
- **A paper is named whole**: where the row scrolls, its swatches widen together until the longest name holds on its two lines, up to half the row, as
  two of Fujifilm's differ by their last word alone. The maker's name is left out, the house's own kept.
- **The wheel is left to the white balance's keys** on the phone's side.

## Its controls

- **A slider is one long squircle blob**, − value + inside it (an amount filled flat from its rest, a middle one a dial ruler the finger carries, its value's tick under a fixed index; flat, the relief later, owner r27), no ↺ (owner, r24: a double tap on the track
  or the block's menu resets). From one slider to the next the blob stays put, only its value traced again from rest, never a fade, and where no blob lay it opens from its centre. Its keys (Auto) stand off it, between it and Done and in Done's own shape (owner's call, 2026-12-24, over a capsule on the face), ringed while they hold, on
  the face's quieter ground; so do the crop's mirror, its quarter turn and the measuring window's reset (`ui/Beside.kt`). The face gives them their room.
- **No typed entry**: − and + step one place of the shown readout (searched out from the slider's place, never a far end drawn), held they repeat
  as one undo step (owner's call, 2026-12-18 list); a slider held still turns at a quarter of its speed.
- **A slider on notches alone** (a digital photo's grain, halation, bloom and exposure) is the stepped slider (`ds/Steps.kt`; owner, 2026-12-20): its notches as evenly spaced dots on the blob's
  foot, the rest's ringed, the one stood on a pill; a drag walks a notch per dot's spacing with a tick, a tap lands on the dot
  under it, − and + a notch each.
- **The white balance's keys, on the phone's side, are a wheel on the slider's face**, turned by a drag with a tick per option or by its ‹ ›, no list (r29). A slider and a wheel share one face kept, their contents handed over on it, the drum turning in; a wheel's names are whole, at least a gap apart (owner, r33).
  On its side, the square put away, the white balance's keys turn on it and end on Custom (`keys_by_hand`), chosen, once the square moved by hand (r31).
- **A hand's sweep through a choice is one undo step** (`Core::begin_gesture` holds every command until it lifts). Undo and Redo open the effect they changed.
- **Undo or Redo held runs on step by step** (owner's call, 2026-12-23, on a mock-up): each step follows the last sooner, from 260 to 110 ms
  (`ButtonStyle.repeatMs`), a tick each, the photo changing live, until the finger lifts or nothing is left. The two keys say no name when held.
- **No swipe goes from one setting to the next** (owner's call, 2026-12-23, who refused it on the same mock-up): Done returns to the row.

## The photo under the hand

- **The photo takes no edit but the measuring window's sides while it is shown, the crop's and the dust's while their tool is up**: two fingers zoom and pan, a double tap goes to 100 % as the second tap comes down, never as it lifts (2026-12-22), a long press shows Before, a swipe down at fit leads back
  to the grid (owner, r28, r29): the photo lifted at once, going with the finger and shrinking, the bar leaving off the
  top and the tools off the foot (sideways on its side) as the grid comes, then flown from where it was let go into its
  tile, the grid's scroll keeping that tile in sight; photos change by a swipe of the photo at fit, the neighbour's tile sliding in beside it, the roll's ends a rubber band with a tick.
- **A zoomed photo turns to the next one at its own edge** (owner's call, 2026-12-23, on a mock-up; `ui/Brink.kt`): one finger pans it to its
  edge, and only the run that edge refuses moves the photos, the next opening whole past 22 % of the stage (`pageCommitZoomed`), a tick as the
  finger crosses it. A fling that merely meets the edge turns nothing, one begun there does; a second finger ends it.
- **The lift** (r31, r32): the photo lifted to the grid is the one the stage stands on (`onStage`, an open
  still pending included), from the engine's own rects, the ground covering the whole stage, never a guessed place; a
  copy of the screen counts only for the lift and photo it was read for, and gives way to the tile drawn again as the
  photo left; a swipe still settling sets down before a lift; a drag down pages only nearer the horizontal; a swipe down
  from near fit covers the photo where the stage shows it.
- **The film base's point** is laid on the photo (photo space) as its tool is taken up; the base is picked as the finger lifts (owner, 2026-12-22); a touch that moves nothing picks nothing.
  **The hand never waits on it** (owner's call, 2026-12-23): the point, its loupe and its tool go as the finger lifts, the photo free to
  swipe, and the engine reads behind; it is said aside as it lands.
  **A flick along is the next photo's, never a pick** (owner's call, 2026-12-23): quick and still at a page's pace as it lifts, it leaves the
  black as it was and pages (`flicked`); while the base is still asked the point waits on the photo it lands on.
- **The black is laid with no hand where the bare film is sure** (owner's ask, 2026-12-24): by Prepare for a roll, said on its grid in the words a
  hand's pick has, and as a photo alone opens, said once. The tool's point stands where the photo on screen holds that black, asked of the engine on
  each photo (`Core::find_base`), never the place of another photo's pick; left unmoved over a black already laid, its check lays nothing. Not
  sure, the base is asked as before with the point already on the best guess, so its check is often enough. No new screen.
- **A photo paged opens as it arrives**, half a pixel from its place (`pageRest`), never held for its spring's unseen tail.
  In a roll one black holds for every photo of the folder (owner's call, 2026-12-23): the word said aside tells it, and on the next photo the point
  stands where that photo holds it. A photo opened alone keeps its own.
  Placed, it owns the stage (r32): a drag anywhere moves it by
  the finger's travel, nothing pans or zooms meanwhile; a crosshair round its ring. Its loupe stays open over it
  as long as it stands, read again as each frame lands, the point shown from its photo's place before the first frame
  (owner, 2026-12-20: no tap sets it, so nothing jumps under the finger).

## How a photo loads

- **A tap always answers in the editor** (owner's call, 2026-12-22: the wait belongs there, not in the grid, for a touch is always
  rewarded): the tile leaves at once and the bar, the tools and the settings come in after it, one after the other (`chrome`).
- **The tile is seen to come** (owner, 2026-12-22, who saw the editor and no way to it): it lifts off the grid tipped back, grows, and lies
  down at its place (`PhotoFlightStyle`), sharp or not. It moves on the frames drawn (`carryIn`): the open's own work starts with the
  same tap, and a movement on the clock would be over before the screen draws again.
- **It leaves from where the finger found it and lands on a whole photo** (owner, 2026-12-23, who saw it badly placed at times): the
  grid never scrolls under a tile tapped, even one the edge cuts, and leaving the editor ends its zoom, which the engine else
  carries to the next photo.
- **A photo still on its way home holds back no tap** (owner's call, 2026-12-23): another tile tapped leaves at once while the first
  goes on to its own; tapped again itself, the first turns back from where it is. While a tile goes in, no other is taken.
- **It never blurs meanwhile** (owner's call, 2026-12-22): a photo not yet sharp rests in the middle of its place no larger than the
  grid drew it (`rested`), the mark under it when the wait lasts, and grows as soon as a sharp picture stands (`RollModel.sharp`).
  A Back takes it from where it rests; with the animations off it stands there, then gives way to the photo.
- **On a cold launch or from a swipe**, the stage shows the photo's tile, converted as the grid shows it, never the file's own
  unconverted picture; no grey shape, the bare canvas until one is drawn. It lies on the very rect the render will
  land on (`Core::placed`, read before the open), zoomed too, then dissolves over the render as the desktop's canvas
  does (240 ms, linear, a cut under reduced motion).
- **What it loads on is sharp once the engine has read the roll ahead** (owner's call, 2026-12-22: 0 ms felt): a 960 px picture of the photo as
  it now stands (`Core::standIn`), read from the disk for the open photo and its two neighbours, takes the tile's place, so the tile touched grows at once; an edit leaves it
  behind until the engine draws it again, the tile standing meanwhile. No blur says it is not final.
- **The phone's own times lie under Home's update key** while the app is developed (`update/Times.kt`): a speed is judged there, never guessed.
- **While a finger swipes the photo** (owner's list, 2026-12-18) it keeps its last render, never its tile, and the
  stage itself moves with the finger, no copy of it awaited (2026-12-19: the surface follows its view's place frame by
  frame), the neighbour's best picture sliding in beside it past the gap; one recogniser owns the stage (pinch, double tap, hold for Before
  from any point, swipe); swipes chain at any speed while an open is pending, the neighbour held until its own
  tile or ask lands, never the bare plate.
- **Only the photo landed on is opened** (settings, RAW, render): an open or
  place read queued for a photo left never starts, and one ending late lands nothing, never moving the strip or stage.
