# Export and files

Read before touching an export, sharing, or what is written beside the photos.

- **An export runs in the background** (owner's call): the process owns it, so closing the sheet, editing, opening
  another roll or leaving the app lets it run on, its progress in the notification; one screen says it.
- **The photos of an export go into the roll's pocket, one as each is written** (owner's call, 2026-12-22; `ui/Gathering.kt`),
  then it closes, with no check mark. It wears its sticker from the start and leans as Home's does (owner, 2026-12-22).
  Nothing sticks out of a pocket once shut.
- **The export is one screen** (owner's call, 2026-12-22; `ui/ExportScene.kt` draws it, `ui/Export.kt` holds its keys): the
  open photo, on the very picture the editor shows (never its tile, a blur that wide), steps back into its roll's contact
  sheet over the roll's own pocket, open and empty. Under it, on one line,
  this photo or the roll, JPEG or TIFF; one key says how many and what weight. The key, or the sheet pulled down to the
  pocket, starts it; Stop leaves on the sheet what is still to export. Done, only the folder, View and Share stand there,
  and the choices are back once it is closed.
- **How far it has gone is one centred line** (owner's call, 2026-12-22; `RunWords`): a small ring filled over the whole run,
  "Photo 12 of 36", and the engine's own step rolling to the next. No bar, no count of steps, no time left: four facts
  under the pocket were too many. A step is held long enough to be read, and never named before the engine is at it.
- **The pocket stands well above the keys** (owner's call, 2026-12-22): its air under it grows with the screen (`ContactStyle.foot`).
- **A roll is written from its last photo**, so each leaves from the sheet's foot, the nearest to the pocket, and crosses
  no other; the engine names the files in the roll's order all the same.
- **What the phone wrote goes on at once**: an export done offers View and Share (a `FileProvider`), and the error
  dialog shares the log, so a failure seen on the phone reaches the desktop with its words.
- **The desktop's sidecars**: the phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes from the
  phone to the desktop and back. Its files are read in place (all-files access), never copied.
- **A roll's settings can be copied or sent whole** (owner, 2026-12-23; `roll/RollInfos.kt`): Infos du rouleau, in a pocket's
  menu, unfolds Copier les infos, Envoyer en fichier and Envoyer les N pellicules, every prepared roll in one file. One text:
  what the photos' sidecars say alike once, then each photo's own values. The folder's path, the originals' prints and the
  EXIF artist and copyright are left out; the rolls' and files' names stay. Too long for the clipboard, it goes as a file.
