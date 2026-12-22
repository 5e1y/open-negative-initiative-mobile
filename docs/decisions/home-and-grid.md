# Home and the grid

Read before touching Home's two spaces, the piles, the grids, or the way from one to the other.

## Home's two spaces

- **Rouleaux and Photos, side by side** (owner's call, 2026-12-22): a single photo is a tile of its own, never a pile nor a
  roll among others. The two words stand at Home's foot, under the thumb; a tap or a swipe across goes from one to the
  other (`HomeSpaces.kt`), each keeping its scroll.
- **One blue key beside them, that of the space in sight**: Ouvrir takes a roll's folder, Ajouter takes photos from the
  gallery or the files. The words never move as the key changes; in large text the key stands over them.
- **Home opens on the space last stood on**, the other when that one is empty (`spaceAt`); the app never looks for photos
  by itself. An empty space shows what it will hold, one line on where it comes from, and the same key.
- **The photos lie edge to edge, square, the latest added first** (`SinglesGrid.kt`): three across on a phone, larger while
  a few fill no more than two rows (`photoColumns`), a lone one at the middle; no name, no date, no count.
- **A photo not yet converted is a quiet dark square**, never the orange scan: the tiles are kept on the phone and drawn
  by the engine one at a time, those in sight first (`Singles`), only while Home shows them.
- **A tap opens the photo, its tile growing into the editor; Back shrinks it onto its tile** (`GridFlight`, the roll's own
  flight), with no grid between: the one paged to in the editor is brought into sight before Back.
- **Photos added show at once** at the grid's head while each is laid on its film; one alone goes on to the editor, since it
  was picked to be converted, several stay on the grid.
- **A long press picks, more taps pick more**, then Retirer: nothing is asked, as only ONI's list changes, its message says
  the files stay whole and Annuler brings them back. The edits are kept should the photo be added again.

## The rolls

- **The rolls are piles** (owner's call, 2026-12-18): under ONI's mark centred, every roll an equal pile of its own
  prints (1 to 4, kept in the app's cache, `coverOf`) with its film's canister, the desktop's art drawn by the engine
  (`canister()`), over the top print's corner; one column from the top (400 dp at most, centred), its name centred
  under it, close under the pile as drawn (`drawnBottom`, r31), and no other line (r29); the last opened first, no
  hero.
- **A canister is drawn once per version of the app** (`KeptCanisters`): its PNG waits in the app's cache, since its art
  costs the engine dozens of milliseconds and Home shows it at every launch. An update draws them again.
- **The engine opens behind Home's first frames** (`RollModel.warm`), so the first roll touched finds it ready.
- **On its side** the piles lie in one row scrolled across, each as wide as lets it and its name stand between the
  mark and the key, the row centred while it fits (r33).
- **A pile's face is its roll's own**, never the photo left on, so piles keep their look (r31): it shows its roll's first
  photos in the roll's order, the first on top (`pileTiles`, `pileTop`; r32).
- **A roll opens on its grid of photos** (owner's call, 2026-12-18, as the Photos app); a tap opens the editor, whose Back
  returns to the grid, the grid's Home. The folder holding the single photos has no grid of its own: theirs is Home's.
- **Opened from Home, a roll is dealt from its pile** (r31): gathered to the screen's middle over the ground, its name and a bar under it while it opens and
  its tiles are drawn, then every print is dealt onto its own tile in a shuffled order led by the pile's top photo
  (`RollArrival`), the grid showing as they land.
- **Going back, the pile's top photo's tile flies onto it** (r31): Home is laid unseen as soon as the print flies so its pile
  is there to land on, and a pile-top tile out of the grid's
  sight leaves from the edge of the grid nearest its place (`Flight.reckon`; r32).
- **A cold launch lands on the last photo of the last roll**, and Back leads to its grid (owner's calls, 2026-12-17),
  or on the single photo last open, and Back leads to Home's photos. A folder holding several rolls opens the system's
  picker inside it, no in-app list; a roll card to share comes later.
- **A provisional update key at Home's top end** (owner's call, 2026-12-22): for the time of development, laid over Home
  from `MainActivity` (`update/`), no settings screen for now; hidden while a roll opens or prepares, and during a picking.
