# Export and files

Read before touching an export, sharing, or what is written beside the photos.

- **An export runs in the background** (owner's call): the process owns it, so closing the sheet, editing, opening
  another roll or leaving the app lets it run on, its progress in the notification; one sheet says it, and "Rouleau
  exporté" ends a whole roll's export.
- **The photos of an export go into the roll's pocket, one as each is written** (owner's call, 2026-12-22; `ui/Gathering.kt`),
  then it closes and takes its sticker, with no check mark. The words beside it say the photo and the step.
- **What the phone wrote goes on at once**: an export done offers View and Share (a `FileProvider`), and the error
  dialog shares the log, so a failure seen on the phone reaches the desktop with its words.
- **The desktop's sidecars**: the phone writes the same `<file>.json` and `.oni-roll.json`, so a roll goes from the
  phone to the desktop and back. Its files are read in place (all-files access), never copied.
