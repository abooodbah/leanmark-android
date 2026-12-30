# Reading positions

LeanMark opens a file where the reader stopped. The rules for a place, and
for finding it again in a file that changed, are the desktop app's: see
`docs/reading-positions.md` in
[abooodbah/leanmark](https://github.com/abooodbah/leanmark). The page
(`reader.js`) and the store's rules (`core/Places.cpp`) are copied from there
unchanged. This page has what differs on Android.

## How a file is recognised

Android gives the app no path, and the content address of a file changes
with the app that shares it. So a file is recognised by its name together
with its first line that has a letter or a digit. The app keeps no access to
files and does not ask for any: the reader opens the file again, from any app.

- Opening the file from another app, or a copy of it, finds the place.
- Text changed below the first line does not matter.
- A renamed file, or one with a new first line, counts as a new file.
- Two files with the same name and the same first line share one place. If
  their text differs, the rules for an edited file apply.
- Shared text works the same way, with its subject as the name.

Only a 64-bit hash of the name and the line is saved, never the text itself.

## When it is saved

The page saves about a third of a second after scrolling stops. When the
reader leaves the app (`onPause`), the app asks the page to save at once,
because Android may end the process without another word.

A place at the top of the file is no place: the file's line is removed.

## Where it is saved

`places.txt` in the app's private `no_backup` folder: at most 1,000 files and
256 KB, the oldest dropped first. A save writes a new file and renames it over
the old one. A missing, damaged or unwritable store never keeps a file from
opening. It is not part of any backup.

## Removing the places

"Forget all reading positions" in the settings sheet deletes the store.
Clearing the app's storage in Android's settings, or uninstalling, does too.

## Tests

- `ReadingPlacesTest` (JVM): what a file is recognised by.
- `native-tests` (the desktop's core tests): the store and its limits.
- `PlacesTest` (device): reopening, another address, an edited file, another
  text size, saving on pause, a damaged store and the button.
