# Home and the grid

Read before touching Home's two spaces, the pockets, the grids, or the way from one to the other.

## Home's two spaces

- **Rouleaux and Photos, side by side** (owner's call, 2026-12-22): a single photo is a print of its own, never a pocket nor a
  roll among others. The two words stand at Home's foot, under the thumb; a tap or a swipe across goes from one to the
  other (`HomeSpaces.kt`), each keeping its scroll.
- **One accent key beside them, that of the space in sight**: Ouvrir takes a photo or a roll's folder, Ajouter takes photos. The words never move as the key changes; in large text the key stands over them.
- **Both keys raise ONI's own chooser** (owner's call, 2026-12-23, `FolderSheet.kt`, `Folders.kt`), never Android's: that one takes
  files or a folder, never both, has no Cancel an app can add, and its Back climbs to the phone's root before it goes.
  - Annuler stands at the foot's start wherever one is and puts it all away at once; Back goes up one folder.
  - It opens beside the last roll (Ajouter: where the last photo was, else the camera's folder). The disks are tabs, those plugged
    in first; one taken out says so in place and its folders return with it.
  - A folder is a row, its first three photos fanned; gone into, they fly to its first tiles, and back onto their row on the
    way up. A tap opens a photo alone, a long press picks several, the accent key opens those picked, else the folder as a roll.
  - Left out: what holds neither photo nor folder, hidden files, a roll's `exports` beside its scans, the system's `Android`.
    The phone's own camera lays its latest first; any other folder counts up.
  - Pictures are read by path (`Core::file_picture`): the tile kept of a converted photo, else the file's own, only in sight.
  - Android's picker is left to a moved roll looked for again and to the flat-field.
- **Home opens on the space last stood on**, the other when that one is empty (`spaceAt`); the app never looks for photos
  by itself. An empty space shows what it will hold, one line on where it comes from, and the same key.
- **The photos lie as loose prints, the latest added first** (Claude's reading of « Tranches », 2026-12-24, over tiles edge to edge;
  `SinglesGrid.kt`, `ds/LoosePrint.kt`): each square in its own paper edge, a gap between them, so they are objects as the
  rolls are; three across on a phone, larger while a few fill no more than two rows (`photoColumns`), a lone one at the
  middle; no name, no date, no count. A roll's own grid stays edge to edge.
- **A photo not yet converted is a quiet dark square**, never the orange scan: the tiles are kept on the phone and drawn
  by the engine one at a time, those in sight first (`Singles`), only while Home shows them.
- **A tap opens the photo, its tile growing into the editor; Back shrinks it onto its tile** (`GridFlight`, the roll's own
  flight), with no grid between: the one paged to in the editor is brought into sight before Back.
- **Photos added show at once** at the grid's head while each is laid on its film; one alone goes on to the editor, since it
  was picked to be converted, several stay on the grid.
- **A long press picks, more taps pick more**, then Retirer: nothing is asked, as only ONI's list changes, its message says
  the files stay whole and Annuler brings them back. The edits are kept should the photo be added again.

## The rolls

- **A roll is a photo lab's pocket** (owner's call, 2026-12-22, over the piles of 2026-12-18): its first photos fanned out of it, five at
  most, in the roll's order, the first on top at the right (`pileTiles`); its name large on the front, its count raised after it,
  its film's canister as a small die-cut sticker. A roll not prepared yet shows its negatives, in bare paper with no sticker
  until a film is chosen for it.
- **The rolls lie on a shelf, seen by their spines** (owner's call, 2026-12-24, « Tranches », over a column of standing pockets;
  `ui/Shelf.kt`, `ds/ShelfStyle.kt`, `ds/SpineStyle.kt`): from the top, the last opened first (400 dp at most, centred), a spine
  bearing its roll's name, its count and its canister. The one the scroll brings to the middle stands up on its foot and
  opens its fan, the others lying down again: the finger alone moves them, and the scroll comes to rest on a roll.
- **A pocket's colours are always its film's** (owner's call, 2026-12-22, who took bare paper and black out of the choices): they are read off the canister's own
  art (`pocketColours`), so a film of the person's own has its pocket too. They are read once, at one size
  (`COLOURS_READ_AT`): read off each screen's own sticker, nearly half the films changed colour from one screen to the next.
- **Each new roll is given its pocket at random** (owner, 2026-12-22, who refused one the same for all): its shape among thirteen
  and its paper among eleven are drawn once, the first time the roll is seen, then kept with it on the phone
  (`roll/PocketLooks.kt`). Nothing asks for it as a roll is added. A folder moved keeps its pocket, a roll taken out loses it.
- **The workshop is reached from the roll's menu alone** (`ui/PocketStudio.kt`): the pocket held in the middle, its real photos in it,
  its shapes and papers at the foot. It is kept as it is chosen, so no key confirms it; Au hasard draws another. The
  finger turns the pocket, a tap closes and opens it. Every shape stands on one line, so its foot never moves.
- **There is one pocket** (owner, 2026-12-22): `ds/Pocket.kt`, dressed in its roll's look (`RollModel.looks`), wherever a pocket shows,
  a wait included. A generic one is never drawn for a roll.
- **Every screen has a roll's pocket from `rollPocket`** (owner, 2026-12-22, who saw the export's differ from Home's): its look, film
  colours, name, count and sticker, never put together on the spot (`OnePocketTest`). It stands as Home's does, the same lean.
- **The workshop's pocket is one pocket from Home and back** (owner, 2026-12-22, on the mock-up; `ui/Workshop.kt`): it leaves its
  place toward the eye, its fan drawn together in the air, the others leaving past the nearer edge, then the tools come one after
  the other; Back takes it home in its new look. Turned round on its way, it goes on from where it is.
- **Another pocket never replaces one by a cut** (`ds/PocketReel.kt`): the prints come out and wait, the next shape slides under them as on
  a belt, they drop in, the sticker peeled off and pressed again; another paper is the same pocket turned over. Au hasard runs
  along the row through four pockets, slowing onto the one drawn, always another shape, the plates following what passes.
  Without motion the new one dissolves over the old.
- **Nothing is made while the workshop moves** (owner, 2026-12-22, who found it jerky): the large pocket is made while its prints come
  out, the small ones take its paper once it has landed, from the one taken outward, and the next draw is made ahead, at rest.
- **A pocket is sharp to the pixel and drawn in 2D**: each sheet is baked once at the screen's own density, then laid in perspective
  every frame, in a fixed order, the prints between back and front. No 3D engine; Home keeps the pockets it showed last.
- **No title on Home** (owner, 2026-12-22): it is known by its pockets, not by the app's name.
- **The fan opens as its pocket stands up**, and closes as it lies down. A finger sliding across the prints lifts them one by
  one; on the pocket itself the swipe still turns Home's page.
- **The prints move together, calm and damped** (owner, 2026-12-22): they lean with the scroll by 1.6 degrees at most, all
  alike, on a spring that never passes its place. A livelier one, each print on its own, read as random and too much.
- **On its side** the pockets stand in one row scrolled across, with no spine to read: each as wide as lets it stand over the
  key, open near the row's middle, the row centred while it fits (r33); the finger slides the row there, never the prints.
- **A pocket held shows its roll's menu** (owner, 2026-12-22): Personnaliser la pochette, Préparer à nouveau, Réinitialiser les
  réglages, Afficher dans Fichiers, Infos du rouleau, Retirer de l'accueil. Reset opens the roll on its grid, so what goes back is seen, then
  lays on every photo what its Prepare did, in one step (`Core::reset_roll`): nothing is asked first, its notice counts the
  photos and takes it back. It is left out for a roll never prepared or a folder that takes no writing.
- **That menu is the editor's ⋯** (owner, 2026-12-22): one component, `Popover` and `PopoverRow`, the same card, rows and
  movement on both, and one glyph for an action both offer (Prepare again is the scan). It opens under the pocket, over it
  near the screen's foot, beside it on its side; the pocket stays lifted, the others dimmed.
- **A pocket is ready before it comes in sight** (owner, 2026-12-23, pockets that popped in a scroll; `ui/PocketsAhead.kt`): behind Home, the
  next four are made whole with their prints, the nearest first, then a draft of the others on half their pixels a side, which stands in
  only until the whole one is made and gives way with no dissolve. What is kept is a share of the memory the phone gives the app, let go
  when the system caches it: 72 MB held five pockets, so each scroll made them again.
- **A canister is drawn once per version of the app** (`KeptCanisters`): its PNG waits in the app's cache, since its art
  costs the engine dozens of milliseconds and Home shows it at every launch. An update draws them again.
- **The engine opens behind Home's first frames** (`RollModel.warm`), so the first roll touched finds it ready.
- **A roll opens on its grid of photos** (owner's call, 2026-12-18, as the Photos app); a tap opens the editor, whose Back
  returns to the grid, the grid's Home. The folder holding the single photos has no grid of its own: theirs is Home's.
- **Opened from Home, a roll's pocket dives to the foot and its photos fly to the grid** (owner's call, 2026-12-22; `RollArrival`,
  `Pouring`): each rises straight and flat until its foot clears the pocket's lip, then turns onto its own tile. Only the
  tiles in sight fly, so a half frame's 72 photos cost what 12 do.
- **Each photo leaves the pocket as it is really loaded** (owner's call, 2026-12-22): the grid is laid as soon as the roll is read, its
  tiles drawn one by one while its first photo opens under it, never after; the pocket's fan breathes while the next is read.
- **An open roll keeps its own pocket at its head** (owner's calls, 2026-12-23; `ui/RollHead.kt`, `ui/HeadPlan.kt`,
  `ds/HeadStyle.kt`): it stands over the grid as Home draws it, open and empty since its photos lie under it, never shown
  twice. The grid need not start as high as it can: that room is the pocket's.
- **It lies down as the photos go up, and its spine is then the roll's title** (owner's call, 2026-12-24, « Tranches », over a
  small pocket filling in the bar): the same spine as on Home's shelf, under Back's line. The finger alone moves all of it.
  The photos scroll as any list does: three tiles leaving the grid to fly into the pocket were tried and judged too much
  (owner, 2026-12-23). Let go halfway, the head goes on to the nearer of its two places.
- **Its actions are four round keys on Back's own line** (owner, 2026-12-23, over keys under the pocket or a ⋯): Exporter,
  Personnaliser la pochette, Préparer à nouveau, Réinitialiser. They never leave it, the spine lying under them. The pocket,
  standing or lying, opens the menu Home's long press opens, without Retirer de l'accueil.
- **After its photos have flown out, the pocket slides under them up to the head**: no photo is ever before its front. A
  touch lands them all; the grid answers to the hand while the pocket still climbs.
- **Going back, the pocket itself glides from the head to its place on Home** (`Homeward`), the photos it filled with going
  down in it, then Home's own coming up. This replaces the lone tile that flew onto the pile (r31), which now would cross
  the pocket's front. The held back swipe drives the same way. Straight from the editor, the photo still flies into it.
- **A roll opened from Home shows its top; come back to from a photo, it shows that photo**, the pocket then lying down if
  the photo is far down.
- **While a roll is prepared the pocket stays lying down**, the run's own line beside Back; it stands up as the grid is
  handed over. On its side, or with under a row and a half of photos left in sight, it stays lying down too, the four keys
  beside its spine where the width allows.
- **A copied look lies at the grid's foot, in a disc of its photo** (owner's call, 2026-12-23, on a mock-up; `ui/LookBrush.kt`): dragged over
  the photos, each one it passes takes the look, the disc 44 over the finger so the photo aimed at is seen; its tile is drawn wearing it at
  once (`Core::pasted_tile`), and all is laid in one undo step as the finger lifts, the notice offering the way back. Tapped, each photo
  tapped after it takes the look, until it is tapped again. Pulled down it is let go, a cross on it first. The single photos on Home have none yet.
- **The export asked from the grid opens over the grid**, and closes back onto it, but once the whole roll is written (`export-and-files.md`).
- **The app opens where it was left**: on Home when it was left on Home, its opening then played (2026-12-22, for « Les
  pellicules » to be seen; `docs/decisions/screens.md`), else as below.
- **A cold launch lands on the last photo of the last roll**, and Back leads to its grid (owner's calls, 2026-12-17),
  or on the single photo last open, and Back leads to Home's photos. A folder holding several rolls opens the system's
  picker inside it, no in-app list; a roll card to share comes later.
- **That photo comes back out of its pocket** (owner's call, 2026-12-22; `ui/Return.kt`): once the splash opens, its roll's own pocket comes
  up from under the screen, the photo leaves it for its place, the pocket goes, the editor comes in around it, while the engine opens
  the roll. A touch ends it. A single photo has no pocket: it stands at its place, as with the animations off. That place is the
  engine's only once a canvas is laid (2026-12-23): told before, it was a stamp past the top left corner, where the photo flew.
- **After a crash, the launch stays on Home** (2026-12-22, the phone crashing at every launch on the photo it went back to): its line says so,
  the roll left is one tap away, and no RAW is read before that tap, so the update key is always in reach.
- **A provisional update key at Home's top end** (owner's call, 2026-12-22): for the time of development, laid over Home
  from `MainActivity` (`update/`), no settings screen for now; hidden while a roll opens or prepares, and during a picking.
