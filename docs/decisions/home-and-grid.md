# Home and the grid

Read before touching the piles, the grid, or the way from one to the other.

- **The home screen is the rolls' piles** (owner's call, 2026-12-18): ONI's mark centred and its one key; every roll an
  equal pile of its own prints (1 to 4, kept in the app's cache, `coverOf`) with its film's canister, the desktop's art
  drawn by the engine (`canister()`), over the top print's corner; one column from the top (400 dp at most, centred),
  its name centred under it, close under the pile as drawn (`drawnBottom`, r31), and no other line (r29); the last opened first, no hero.
  Home's foot holds a second key since single photos came, Open photos (owner's call, 2026-12-20: `colour-and-single-photos.md`).
- **On its side** the piles lie in one row scrolled across, each as
  wide as lets it and its name stand between the mark and the key, the row centred while it fits (r33).
- **A pile's face is its roll's own**, never the photo left on, so piles keep their look (r31): it shows its roll's first
  photos in the roll's order, the first on top (`pileTiles`, `pileTop`; r32).
- **A roll opens on its grid of photos** (owner's call, 2026-12-18, as the Photos app); a tap opens the editor, whose Back
  returns to the grid, the grid's Home.
- **Opened from Home, a roll is dealt from its pile** (r31): gathered to the screen's middle over the ground, its name and a bar under it while it opens and
  its tiles are drawn, then every print is dealt onto its own tile in a shuffled order led by the pile's top photo
  (`RollArrival`), the grid showing as they land.
- **Going back, the pile's top photo's tile flies onto it** (r31): Home is laid unseen as soon as the print flies so its pile
  is there to land on, and a pile-top tile out of the grid's
  sight leaves from the edge of the grid nearest its place (`Flight.reckon`; r32).
- **A cold launch lands on the last photo of the last roll**, and Back leads to its grid (owner's calls, 2026-12-17). A folder holding
  several rolls opens the system's picker inside it, no in-app list; a roll card to share comes later.
