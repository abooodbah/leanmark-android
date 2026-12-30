# Changelog

All notable changes to LeanMark for Android. The project follows semantic
versioning. The release notes for each version are in `docs/releases/`
(from 0.2.0) and, shorter, in `fastlane/metadata/android/en-US/changelogs/`.

## Unreleased

The reader page and the Markdown core from the desktop's next version.

### Added

- A file opens where you stopped reading it, also after it was edited, in
  another text size, or when another app shares it. Only hashes and numbers
  are saved, on the phone, for the last 1,000 files. "Forget all reading
  positions" in the settings sheet removes them. The rules are in
  `docs/reading-positions.md`.
- Russian interface, from desktop 0.13.0. The app shows it when the phone's
  language is Russian, and the Language choice lists Русский. The app's own
  messages are Russian where the desktop has them and English otherwise.
  On a screen up to 420 dp wide the Copy button shows an icon in Russian.

### Changed

- From desktop 0.13.1: Find is faster in long documents, and documents with
  thousands of footnotes open faster and use less memory.
- Documents with many Mermaid diagrams finish drawing sooner. A diagram is
  measured apart from the document, so the document is not laid out again
  for each label. The colours of search matches are set only on the elements
  that hold a match, which makes every long document open sooner and use less
  memory.
- Opening a file asks the app that shares it once for its name, size and
  time, not four times.

## [0.4.0] - 2026-12-15

The reader page and the Markdown core from desktop LeanMark 0.12.0.

### Added

- Math: TeX between `$...$` and `$$...$$` typeset offline with KaTeX
  0.19.1, from desktop 0.9.0. KaTeX's script, stylesheet and fonts ship in
  the APK and load only for a document with math.
- Callouts (`> [!NOTE]`, `[!TIP]`, `[!IMPORTANT]`, `[!WARNING]`,
  `[!CAUTION]`), footnotes, front matter as a table, and code colours with
  highlight.js 11.12.0, from desktop 0.12.0. highlight.js loads only for
  a document with a fenced block that names a language.
- A copy button on code blocks, from desktop 0.12.0. On a phone a tap on
  a block shows it. The app puts the code on the clipboard and says
  "LeanMark could not copy to the clipboard." when Android refuses the
  copy.
- Japanese interface, from desktop 0.9.0. The app shows it when the
  phone's language is Japanese, and the settings sheet's Language choice
  is System, English, 简体中文 or 日本語. The reader page uses the
  desktop's Japanese strings; the app's own messages use Android
  resources with the desktop's Japanese where the desktop has it, and
  English otherwise. Settings saved by 0.3.0 read the same.
- The settings sheet names the running version, as desktop 0.10.0 does.
  The desktop's check for new versions is not included: the app has no
  network permission, and Google Play handles updates.

### Changed

- The release APK grows from 2,261,389 to 2,687,638 bytes. KaTeX's
  script, stylesheet and fonts are 340,009 bytes of that, highlight.js
  43,620.
- On screens up to 360 px wide the toolbar buttons have 8 px at each side
  instead of 10, so the Japanese labels fit at 320 dp.

## [0.3.0] - 2026-11-18

The reader page and the Markdown core from desktop LeanMark 0.8.0.

### Added

- Simplified Chinese interface, from desktop 0.8.0. The app shows it when
  the phone's language is Simplified Chinese (zh-CN, zh-SG, zh-Hans), and
  the settings sheet has a Language choice: System, English or 简体中文,
  saved like the theme. The reader page uses the desktop's Chinese strings;
  the app's own messages use Android resources with the desktop's Chinese
  where the desktop has it, and English otherwise. Settings saved by 0.2.0
  have no language and follow the phone.
- Release files: the APK and the bundle carry a build provenance
  attestation, checked with `gh attestation verify`.

### Fixed

- A document with fewer than two second- or third-level headings, so no
  "On this page" list, was shown in a 220 px column on screens 1180 px wide
  or more, such as a tablet in landscape (desktop 0.7.1).

### Changed

- A theme change draws diagrams again only when their colours change, and
  the app no longer sends a chosen theme back to the page. On a 1 MiB
  document with 11 diagrams the theme switch takes about half as long.
- Documents with many repeated headings open faster (desktop 0.7.0).

## [0.2.0] - 2026-11-06

### Added

- A settings sheet with the theme, the text width (Narrow, Wide, Full) and
  the zoom, from desktop 0.6.0. Back closes it.
- "On this page" as a sheet on a phone, with the section you are reading
  highlighted.
- A coloured dot on the theme button.

### Changed

- Zoom and pinch enlarge only the document, not the toolbar.
- The APK is 2.3 MB instead of 4.1 MB.
- Switching the phone between light and dark keeps your place.

### Fixed

- The note for a missing image follows the theme.

## [0.1.2] - 2026-10-30

### Changed

- The APK on GitHub is signed with a stable release key, so later versions
  install as updates.

## [0.1.1] - 2026-10-29

### Fixed

- The toolbar fits a phone screen; the Open button was cut off.

## [0.1.0] - 2026-10-29

- First release: a read-only Markdown viewer with the desktop reader and
  Markdown core, Mermaid diagrams, five themes, find, section and file copy,
  and a diagram viewer. No permissions and no network.
