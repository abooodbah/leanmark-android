# Progress

Updated with every merge. The next session starts here.

## Round 0.5.0

- Version 0.5.0 (versionCode 7): reading positions and Russian. The reader and
  core are pinned to desktop LeanMark v0.14.0 (cf351d4). Notes: `docs/releases/v0.5.0.md`.

## Done

- Gradle project: Kotlin, classic Views, no AndroidX or other libraries in
  the app. compileSdk and targetSdk 36, minSdk 26.
- Manifest: no permissions; open-with filters for Markdown (VIEW and SEND);
  WebView metrics and Safe Browsing off; backup off.
- Reader (PR #2): the desktop reader page and the desktop's C++ Markdown
  core (md4c) through JNI. Requests other than the listed reader files get
  an empty 403; navigation is refused; content:// only; 32 MiB limit;
  section and whole-file copy; back closes the diagram viewer; rotation
  keeps the place; a crashed renderer is replaced.
- Themes (PR #3): System, Light, Dark, Dim and Dusk from desktop 0.5.0,
  with the theme button shown on phones.
- Phone toolbar (PR #5): Find, Copy, theme and Open fit one row from 320 dp.
- Store texts, data safety, content rating, closed-test plan, Play graphics
  and screenshots in `store/`; fastlane metadata; a GitHub Pages site for
  the closed test; signing steps in the README.
- Releases: v0.1.0 and v0.1.1 (pre-releases, throwaway key) and v0.1.2
  (2026-10-30, the first APK signed with the stable release key). The
  "Release files" workflow attaches the APK, the bundle and their sums; the
  "Play bundle" workflow builds the upload-key bundle as an artifact.
- Build provenance attestations (PR #33): the "Release files" job may
  request an OIDC token and write attestations, and runs
  `actions/attest-build-provenance` v4.2.2 (pinned to 4d10147) on
  `LeanMark-<version>.apk` and `.aab` after they are signed, checked and
  hashed, before they are attached. The release is created as a draft and
  published after the run. `scripts/check-release-workflow.py` checks this
  in CI, since the workflow runs only for a tag; it has not run for a tag
  yet. The README says how to check a download with `gh attestation
  verify`.
- CI: lint, JVM tests, the desktop core's tests (ctest), release APK and
  bundle, the permission check, instrumented tests on API 26 (WebView 69)
  and API 34 (WebView 113), budgets against the base branch and an empty
  app, APK contents, the arm64 download size and a native-library
  breakdown. Mutation check: `mutations.yml` with `mutations/*.json`.
- Test waits made sturdier after failures with no app change on the
  API 34 emulator: HighlightTest scrolls again until the page stays at
  its target (PR #35); a swipe that the WebView drops after a document
  appears is retried, up to three times (PR #37); CodeCopyTest waits for
  the page to stop moving before it picks a block (PR #43) and taps a
  block again, up to three times, when its copy button does not show
  (PR #46). On the API 26 emulator, VersionTest and PhoneLayoutTest wait
  for reader.js to show the start page, not only for its pane, before
  they use it (PR #56).
- 0.2.0 plan (PR #15), below.
- Smaller APK: the native library exports only its JNI entry points (PR
  #17, APK 4,103,101 to 2,253,125 bytes) and the APK carries no Kotlin
  metadata (PR #18, 13,728 bytes less). CI checks both.
- Page work timed in the budgets job (PR #16): theme, zoom, find, rotation,
  dark mode and the steps of opening a file, with Java allocations. Mutation
  entries can name the test classes to run.
- Fewer copies when a file opens: a file of known size is read straight
  into its array (PR #21) and the document message is built once from the
  rendered bytes (PR #22). Java allocations up to large.md on screen went
  from 13,461 to 12,350 KB (#21, run 41993382698) and from 13,823 to
  10,111 KB (#22, run 41993441975).
- Desktop 0.6.0 port (PR #19): reader files and core from desktop v0.6.0
  (3208af8). Text width (Narrow, Wide, Full) saved as `width` and sent with
  the saved zoom in the host message; settings from 0.1.x open in Narrow.
  Zoom enlarges only the document: WebView text zoom follows only the
  system font size, the page zooms the document, a pinch steps through the
  same levels (or zooms an expanded figure), and a saved zoom is snapped to
  the levels. On a phone the settings panel is a sheet at the bottom
  without the shortcut list, the theme button shows only its dot, and back
  closes the sheet. The missing-image note takes the theme's colours.
  Reader files later from desktop 1e9f20e, whose resize lays the page out
  once: rotating large.md 155 and 165 ms against 452 and 172 ms on main
  (run 42175760521).
- "On this page" as a sheet on phones (PR #24) and the current-section
  highlight from desktop LeanMark (PR #25), with the desktop's look in all
  five themes, beside the document on a wide screen and in the sheet on a
  phone.
- Version 0.2.0 (versionCode 4): notes in `docs/releases/v0.2.0.md` and
  `fastlane/metadata/android/en-US/changelogs/4.txt`.
- Light and dark switch in place (PR #28): the activity handles `uiMode`,
  so it keeps the WebView, the document and the position; only the System
  theme recolours. reader.js's diagram redraw starts two frames later, so
  the new colours show first. large.md: first frame 1,369 to 1,198 ms,
  diagrams 4,550 to 3,228 ms; simple.md 518 to 387 ms (run 42215871681).
- Start time checked (closed draft #27, run 42183359661): 15 cold starts of
  simple.md per build, builds in turns. Median to the document on screen:
  main 1,166 ms, the same APK installed again 1,138 ms, main with the 0.5.0
  reader files 1,206 ms. The 0.6.0 reader costs nothing measurable; the +54
  to +81 ms in earlier budgets runs is base-against-branch spread, which
  read 233 and 224 ms (#25) and 406 and 303 ms (#24) for the same app code.
- v0.2.0 is tagged at b4f61a3 and released with its APK, bundle, debug
  APK, empty app, phone test files and a `.sha256` for each (made from the
  maintainer's computer).
- 0.3.0 plan (PR #30), below.
- Reader files and core from desktop v0.8.0 (PR #31, 0b13685), with
  `scripts/update-reader-assets.sh`; Mermaid and the fonts are unchanged.
  A document without an outline now gets its text column from 1180 px
  wide: on the tablet emulator (pixel_tablet, API 34) in landscape the page
  is 1280 px and the column went from 220 to 720 px. `WideLayoutTest` runs
  on the phones and in a new tablet emulator job. A theme change redraws
  diagrams only when their colours change: the theme switch on large.md
  went from 9,849 to 5,271 ms and from 8,541 to 4,112 ms (run 44313165483,
  two attempts). The Language group of the settings panel stays hidden
  until the app reports a language.
- Simplified Chinese interface (PR #32), from desktop 0.8.0. The page
  opens as `reader.html?lang=en` or `?lang=zh-CN`, so its first paint is
  in the interface language; the host message names the setting and the
  phone's language, which shows the Language group (System, English,
  简体中文) in the sheet. A choice is saved as `language`; settings from
  0.2.0 have none and follow the phone. System follows the language
  Android picks for the app (zh-CN, zh-SG, zh-Hans and zh give Chinese;
  Traditional Chinese gives English), including a per-app language on
  Android 13. The app's own text moved to string resources:
  `values-zh-rCN` has the desktop's Chinese for the three strings the
  desktop translates (`cannot_parse`, `too_large`,
  `open_before_copying`). These have no desktop translation and stay
  English: `cannot_read`, `too_large_for_device`, `no_file_picker`,
  `no_app_for_link`, `changed_copy_again`, `section_too_large`,
  `link_scheme_blocked`, `link_other_files`, `shared_text`, `untitled`,
  `webview_needed`, `webview_none`. The strings android-host.js adds use
  the desktop's keys. The bundle keeps every language in the base APK, so
  a phone set to English can show the Chinese strings; CI checks it. APK
  2,258,929 to 2,261,401 bytes. Tests: `LanguageTest` (11),
  `InterfaceLanguageTest` (11).
- A theme the page chooses is saved and no longer sent back (PR #34), as
  desktop 0.7.0 did on Linux. With the 0.2.0 reader the answer drew every
  diagram again; the v0.8.0 reader already skips that redraw, so the theme
  switch on large.md stays the same: 4,181 against 4,145 ms (run
  44318726659).
- Version 0.3.0 (versionCode 5): `CHANGELOG.md` (new, back to 0.1.0),
  notes in `docs/releases/v0.3.0.md`,
  `fastlane/metadata/android/en-US/changelogs/5.txt`, and two README
  lines on the interface languages and the changelog. Against v0.2.0
  (draft #36, run 44330585001, two attempts): APK 2,251,229 to 2,261,389
  bytes; theme switch on large.md 5,804 and 8,165 to 3,158 and 4,388 ms;
  simple.md drawn less the empty app 172 and 432 to 156 and 412 ms; total
  PSS after large.md 389,605 and 397,726 to 393,418 and 399,873 KB.

- v0.3.0 is tagged at d94d393 and released (2026-11-18) with its APK,
  bundle, debug APK, empty app, phone test files and a `.sha256` for each,
  from the "Release files" run 44405366285. The Play bundle run was
  44404747771.
- After 0.3.0: the Play description (PR #39) and the README, site and
  screenshots (PR #40).
- 0.4.0 plan (PR #41), below.
- Reader files and core from desktop v0.12.0 (PR #42, merged as d5ee01d;
  desktop 00a78ec), with `scripts/update-reader-assets.sh`, which now
  also copies KaTeX 0.19.1 (script, stylesheet, 20 woff2 fonts) and
  highlight.js 11.12.0 from a desktop checkout with `npm ci
  --ignore-scripts`, and the core's `UpdateCheck.h` and `HostJson.h` for
  the desktop's core tests. Math is typeset offline, callouts,
  footnotes, front matter and code colours show as on the desktop, and
  the page loads KaTeX and highlight.js only for a document that needs
  them. android-host.js keeps an in-page link's inline target, such as a
  footnote reference, below the toolbar on WebView 69, which left the
  offset out. APK 2,261,389 to 2,686,770 bytes (+425,381), of which
  KaTeX is 340,009; bundle 2,075,510 to 2,499,832; an arm64 phone
  installs 1,625,706 to 2,035,087 bytes and downloads 1,305,737 to
  1,709,162 (main run 47102066287, branch run 49551564892). Total PSS
  after large.md 3.6%, 1.6%, 0.6%, 5.0% and 4.7% higher and 4.5% lower
  in six budgets runs (49531458147, 49532017251, 49537505741,
  49543189744, 49547756491, 49551564892). Tests: `MathTest` (5),
  `CalloutFootnoteTest` (5), `CodeColourTest` (4), two more in
  `ReaderAssetsTest`; CI run 49551564892, mutations run 49551548221 (14
  of 14 caught). `scripts/mutations.py` gained a `core` suite, the
  desktop's core tests built against the shipped core, for lines only
  those tests reach, such as the md4c change for footnotes.
- Code blocks copied through the app (PR #43): the host message offers
  `copyText`, and the app puts a block's text on the clipboard with the
  label "Code" and answers the page. A clip the clipboard refuses shows
  "LeanMark could not copy to the clipboard.", the desktop's
  `copy.failed`, with its Chinese. `CodeCopyTest` (4) taps a block and
  its button on code.md and on large.md after scrolling and rotating,
  and copies a 1.5 MiB block that the clipboard refuses, in English and
  Chinese. The block had to grow from 768 KiB: API 34 took that clip,
  most likely because newer Android sends a clip's text as UTF-8. APK
  +148 bytes, bundle +810 (run 49558658908). Mutations run 49558641298,
  10 of 10 caught.
- Budgets in alternating order (PR #45): `scripts/measure.sh` times the
  builds in turns and flips their order every round, so neither is
  always timed after the other. simple.md gets six rounds of a warm-up
  start and three timed starts per build (18 starts, was 9); large.md
  gets six rounds in which each build is installed, started once with
  simple.md and then measured on large.md (was three starts in a row per
  build, the first right after the install). The table adds each build's
  lowest and highest drawn times and simple.md's medians when timed
  first and when timed second. `scripts/test-measure.sh` checks the
  order with a stand-in adb in the build job.
- Japanese interface (PR #44), from desktop 0.9.0. The Language choice
  in the settings sheet is System, English, 简体中文 or 日本語, saved as `ja`
  beside `system`, `en` and `zh-CN`, and the page opens as
  `reader.html?lang=ja`. Settings saved by 0.3.0 read the same; 0.3.0
  reads a saved `ja` as System. `values-ja/language.xml` makes System
  follow a Japanese phone or a Japanese per-app language.
  `values-ja/strings.xml` has the desktop's Japanese, word for word, for
  `cannot_parse`, `too_large`, `open_before_copying` and `copy_failed`;
  the twelve strings listed for 0.3.0 stay English. Up to 360 px the
  toolbar buttons have 8 px at each side instead of 10: at 320 dp the
  Japanese labels made the row 3 px too wide and left the find field 94
  px wide. `PhoneLayoutTest` checks the toolbar, the start page, a
  document and the settings sheet at 320 dp in Chinese and in Japanese;
  `JapaneseTest` (6) opens files in Japanese, keeps the choice through
  scrolling and rotation, shows a corrupt and a huge file's messages in
  Japanese and follows a per-app language. CI checks that an English
  arm64 phone gets the Japanese strings. APK 2,686,918 to 2,687,638
  bytes, bundle 2,500,639 to 2,501,015 (run 49597225258).
  `mutations/japanese.json` has 9 entries; the PR gives the run.
- The version in the settings sheet (PR #47), from desktop 0.10.0. The
  host message names the app's version name, `BuildConfig.VERSION_NAME`,
  and the end of the sheet shows "LeanMark" and the version in every
  language. The page shows only a version of the form `1.2.3`, so a JVM
  test checks the version name in `app/build.gradle.kts`. The desktop's
  update check is not ported: the app has no network permission and
  Google Play handles updates, so the host message has no `updateCheck`
  and the page keeps its Updates group and update bar hidden.
  `VersionTest` (4) opens files through `ACTION_VIEW` and checks the
  line on a document, after rotation, on the start page, after scrolling
  large.md, on the error pages for huge.md and a corrupt file, and in
  Chinese and Japanese; `PhoneLayoutTest` checks the sheet with the line
  at 320 dp. The APK stays 2,687,638 bytes; the bundle goes from
  2,501,014 (main, run 49600818821) to 2,501,051 (run 49605620668).
  `mutations/version.json` has 4 entries; the PR gives the run.
- Version 0.4.0 (versionCode 6): `CHANGELOG.md`, notes in
  `docs/releases/v0.4.0.md`,
  `fastlane/metadata/android/en-US/changelogs/6.txt`, and three README
  lines on the interface languages, the current version and the
  attestation example. `mutations/version.json` now breaks `0.4.0`.
  Against v0.3.0 (draft #48, run 49607654802, attempts 1 and 2): APK
  2,261,389 to 2,687,638 bytes; simple.md drawn less the empty app 388
  and 398 to 390 and 407 ms; large.md drawn 3,119 and 3,065 to 3,228 and
  3,383 ms (6.6% over the twelve rounds); total PSS after large.md
  402,199 and 400,507 to 404,047 and 405,080 KB.
- The `screenshots` CI job also runs for head branches whose names
  contain `-store-` (PR #50), so work branches with a fixed prefix can
  take the store screenshots. Branches that start with `store` still do.
- The 0.4.0 release commit (ec44765) measured against v0.3.0 once more
  after the merge, draft #51, run 49620065140: cold start, sizes, the math
  files' share, PSS and jank under "Measured numbers".
- Play description for 0.4.0 (PR #55): the fastlane full description
  names footnotes, callouts, math, code colours, the copy button on code
  blocks, the version in the settings sheet and the Japanese interface,
  and says the math fonts and code colours are part of the app. The short
  description is unchanged. The Play listing itself is the maintainer's.
- The README and the site for 0.4.0 (PR #53): the site names math,
  callouts, footnotes, code colours, the code block copy button and the
  Japanese interface, and says the math fonts and code colours are part
  of the app. The README now says the bundle on a GitHub release is
  signed with the release key, and that the "Play bundle" workflow makes
  the one for Play. showcase.md ends with a formula, a callout and code
  in colour, taken from the desktop's math.md, callouts.md and code.md
  fixtures, and the dark screenshot shows that end; the light one still
  shows the top. The no-math KaTeX test opens code.md instead; a new
  MathTest case checks that the showcase's formula is drawn and that only
  its local picture is refused. The phone layout check skips the MathML
  that KaTeX keeps for screen readers.

## In progress

- Reading positions, Russian and the open-time work, on the desktop's next
  version. The reader page and the core are pinned to a commit of the
  desktop branch (`third_party/reader-assets.sha256`). After the desktop
  release, run `scripts/update-reader-assets.sh` from its tag.

- The v0.4.0 tag, the release and its files, and the Play bundle run.
  Version 0.4.0 is merged (PR #49, ec44765) but not tagged: this session
  could not create the tag. `git push origin v0.4.0` failed with "error:
  RPC failed; HTTP 403 curl 22 The requested URL returned error: 403",
  then "send-pack: unexpected disconnect while reading sideband packet"
  and "fatal: the remote end hung up unexpectedly", and the REST call `POST repos/abooodbah/leanmark-android/git/tags` with
  "Write access to this GitHub API path is not permitted through this
  proxy. (HTTP 403)". So the GitHub release, the "Release files" run and
  the "Play bundle" run are not done; both runs need the tag. The tag goes
  on ec4476586f0694ade28e365238f0a09f3896777f, the merge of #49, not on a
  later commit of main: see "Releasing 0.4.0" below.

## Plan for 0.4.0

Desktop LeanMark released 0.9.0, 0.10.0, 0.11.0 and 0.12.0 after Android
0.3.0 (2026-11-18). Android 0.3.0 has the reader files and the core from
desktop tag v0.8.0 (0b13685), as `third_party/reader-assets.sha256` says;
reader.js, reader.css, the core and CoreTests.cpp match that tag byte for
byte. Sources: the desktop `CHANGELOG.md`, `docs/releases/v0.9.0.md` to
`v0.12.0.md`, and the commits from v0.8.0 to v0.12.0 (00a78ec). Desktop
main has one later commit (#77, a video on the README and site); it is not
in a release, so it is not ported.

### Desktop changes since 0.3.0

| Desktop change | Desktop version | On Android |
| --- | --- | --- |
| Math: TeX between `$...$` and `$$...$$` typeset offline with KaTeX 0.19.1, loaded only for a document with math (#47) | 0.9.0 | Port, with the reader files (step 2). KaTeX's script, stylesheet and 20 woff2 fonts ship in the APK and are served from the reader's own origin, like Mermaid. Nothing is fetched. |
| Japanese interface, and 日本語 in the Language choice (#48) | 0.9.0 | Port (step 4). See below. |
| Japanese file dialog and start-up error boxes | 0.9.0 | Skip. Windows only. Android's file picker is the system's and follows the phone's language. |
| A README section in 日本語 | 0.9.0 | Skip, as the Chinese section in 0.3.0: it would need new Japanese text about the Android app, and only desktop wording is used. |
| Settings name the running version, "LeanMark X.Y.Z" (#53) | 0.10.0 | Port (step 5). |
| Optional update check, once a day against GitHub (#53) | 0.10.0 | Skip. The app has no network permission and Google Play updates it. The app never offers the check, so the page keeps its Updates group hidden. |
| Linux keeps settings groups it does not write | 0.10.0 | Skip. Linux only. |
| Files dragged onto an open window open (#61) | 0.11.0 | Skip. A phone opens files with "Open with", Share and the Open button. |
| Linux AppImage (#56) | 0.11.0 | Skip. Linux packaging. |
| GitHub callouts: `> [!NOTE]`, `[!TIP]`, `[!IMPORTANT]`, `[!WARNING]`, `[!CAUTION]` (#66) | 0.12.0 | Port, with the reader files (step 2). |
| Footnotes, with a one-function change to md4c (#67) | 0.12.0 | Port, with the reader files and the core (step 2). |
| Front matter shown as a table of keys and values (#67) | 0.12.0 | Port, with the core (step 2). Not in the owner's list; it comes with the core, and before it a file with front matter showed a stray heading that moved section copy off by one section. |
| Code colours with highlight.js 11.12.0 and its 36 common languages, loaded only for a document with tagged code (#68) | 0.12.0 | Port, with the reader files (step 2). |
| A copy button on code blocks (#69, #72) | 0.12.0 | Port. It comes with the reader files (step 2). The app then copies the code through its own clipboard, as it does for sections (step 3). On a phone a tap on a block shows the button. |
| The `leanmark` command returns at once in a terminal (#70) | 0.12.0 | Skip. A phone has no terminal. |
| Build provenance attestations (#46) | after 0.8.0 | Already in 0.3.0 (PR #33). |
| Store packs, README pictures, badges and site pages (#43, #50, #55, #57, #58, #59, #63, #64, #65) | after 0.8.0 | Skip. The desktop's store listing, README and site. |
| Pages deployed from a separate job (#51) | after 0.9.0 | Skip. The desktop site's workflow. |

### Japanese on Android

- The reader page: the desktop's Japanese table in reader.js, unchanged.
  The app opens `reader.html?lang=ja` when the interface is Japanese, so
  the first paint is Japanese, and the page marks itself `lang="ja"`, so
  the WebView draws it with Japanese glyphs rather than Chinese ones.
- The setting: System, English, 简体中文 or 日本語, saved as `language`
  with the desktop's names (`system`, `en`, `zh-CN`, `ja`). Settings from
  0.3.0 have `system`, `en`, `zh-CN` or nothing, and read the same: an
  English phone sees no change. 0.3.0 reads a saved `ja` as System.
- System follows the language Android picks for the app: `values-ja` for
  ja and ja-JP, including a per-app language on Android 13 and later.
- The app's own text: `values-ja/strings.xml` has the desktop's Japanese
  for every app string whose English the desktop translates. The others
  stay English, the fallback, and are listed in the pull request and
  under Known gaps. A JVM test checks each Japanese string against the
  desktop's tables, as for Chinese.
- The bundle already keeps every language in the base APK; CI checks that
  an English arm64 phone gets the Japanese strings too.

### Not in this version

- The update check (0.10.0): no network permission, and Google Play
  handles updates.
- Drag and drop (0.11.0), the `leanmark` terminal command (0.12.0) and
  the Linux packages (0.11.0): desktop only.

### Steps

Each step is its own pull request: failing tests first, then the change,
merged when CI is green. This file is updated with every merge.

1. This plan.
2. Reader files and core from desktop tag v0.12.0 with
   `scripts/update-reader-assets.sh`. The script also copies KaTeX 0.19.1
   (its script, its stylesheet and the 20 woff2 fonts) and highlight.js
   11.12.0, the same files the desktop's `scripts/stage-runtime-assets.mjs`
   stages, from a checkout with `npm ci`. It copies the core's
   `UpdateCheck.h` and `HostJson.h` into `native-tests/core/`: only the
   desktop's core tests include them, and they are not built into the app.
   The app serves the new files from the reader origin, and
   THIRD_PARTY_NOTICES.md adds KaTeX, highlight.js, the Octicons callout
   icons and the md4c change. Tests first: a JVM test that the app serves
   exactly the files the core lists for lazy loading plus the others, and
   emulator tests with the desktop's own fixtures (`math.md`,
   `callouts.md`, `footnotes.md`, `code.md`), each opened through
   `ACTION_VIEW` with a `content://` URI: formulas typeset with no request
   blocked, callouts with their titles and icons, footnotes whose links
   stay in the page, code colours in all five themes, front matter as a
   table, scroll and rotation. Measured: APK, bundle and arm64 sizes from
   CI before and after, with the math files' share; cold start, total PSS
   after large.md and jank from the budgets job.
3. Code blocks copied through the app: the host message adds `copyText`,
   and the app puts the block's code on the clipboard as it does for
   sections. A copy the clipboard refuses says "LeanMark could not copy to
   the clipboard.", the desktop's sentence, in Chinese from the desktop's
   table. Emulator test: tap a block, tap its button, and the clipboard
   holds the code exactly.
4. Japanese interface, as above. Emulator tests open a file through
   `ACTION_VIEW` in Japanese, save the choice and use it on the next
   start, keep it through scrolling and rotation, show a corrupt file and
   a file over the size limit with their messages in Japanese, and follow
   a per-app language on API 34. In Chinese and in Japanese, at 320 dp
   wide: the toolbar, the start page, a document and the settings sheet
   fit with no text cut off.
5. The version in the settings sheet: the host message names the app's
   version name, and the sheet shows "LeanMark 0.4.0" in every language.
   No update check. Checked at 320 dp in Chinese and Japanese too.
6. Version 0.4.0 (versionCode 6): `CHANGELOG.md`, README,
   `fastlane/metadata/android/en-US/changelogs/6.txt` and
   `docs/releases/v0.4.0.md`. Then the v0.4.0 tag, the "Release files" run
   and the "Play bundle" run, if this session may create tags.
7. After the release: the README, the site and the screenshots, and the
   Play description in `fastlane/metadata/android/en-US/`.

Every change keeps the stack (Kotlin, classic Views, WebView), adds no
library to the app, and keeps the app without permissions. KaTeX and
highlight.js are files the reader page loads, not app libraries; their
size is measured in step 2.

## Releasing 0.4.0

From a clone of main on the maintainer's computer, in this order: the
tag, the draft release, the "Release files" run, publishing the release,
the "Play bundle" run, then merging #53. The tag goes on the merge of the
version bump (#49), ec4476586f0694ade28e365238f0a09f3896777f, whatever main
has merged since. `--cleanup=verbatim` keeps the notes' first line, which
starts with `#`; without it, git drops that line from the tag message, as
it did for v0.3.0.

```sh
git tag -a --cleanup=verbatim v0.4.0 -F docs/releases/v0.4.0.md ec4476586f0694ade28e365238f0a09f3896777f
git push origin v0.4.0
gh release create v0.4.0 --draft --title "LeanMark for Android 0.4.0" --notes-file docs/releases/v0.4.0.md
gh workflow run release.yml -f tag=v0.4.0
# When the run has attested and attached the files:
gh release edit v0.4.0 --draft=false
gh workflow run play-bundle.yml -f tag=v0.4.0
# When the release is public: the README and site for 0.4.0.
gh pr merge 53 --merge \
  --subject "Bring the README, site and screenshots up to date with 0.4.0 (#53)" \
  --body "The README and the site describe 0.4.0."
```

#53 waits for the release because `pages.yml` deploys `site/` from main,
so merging it puts the 0.4.0 features on the public page. The README on
main already names 0.4.0 since #49. The `--subject` and `--body` keep the
merge commit in the same form as the others, without the pull request's
description. #53 moves itself from In progress to Done in this file.
After it, the tag item under In progress can go.

The "Release files" run attests `LeanMark-0.4.0.apk` and
`LeanMark-0.4.0.aab`, then attaches them with `LeanMark-0.4.0-debug.apk`,
`empty-app.apk`, `LeanMark-0.4.0-phone-test-files.zip` and a `.sha256` for
each. Check a file with
`gh attestation verify LeanMark-0.4.0.apk --repo abooodbah/leanmark-android`.
The "Play bundle" run keeps `LeanMark-0.4.0-play.aab` and its `.sha256` as
a workflow artifact for 7 days; nothing is uploaded to Google Play.

## Plan for 0.3.0

Desktop LeanMark released 0.7.0, 0.7.1 and 0.8.0 after Android 0.2.0
(2026-11-06), and added build provenance attestations on 2026-11-18.
Android 0.2.0 has the reader files from desktop commit 1e9f20e, which is in
0.7.0 but before its last two reader changes. Sources: the desktop
`CHANGELOG.md`, `docs/releases/v0.7.0.md`, `v0.7.1.md`, `v0.8.0.md` and the
commits from 1e9f20e to v0.8.0 (0b13685).

### Desktop changes since 0.2.0

| Desktop change | Desktop version | On Android |
| --- | --- | --- |
| Current section marked in "On this page" | 0.7.0 | Already in 0.2.0 (PR #25). |
| A resize into or out of the narrow layout lays the page out once | 0.7.0 | Already in 0.2.0 (reader files from 1e9f20e). |
| Repeated headings get their ids in linear time | 0.7.0 (#30) | Port, with the reader files (step 2). |
| A theme change redraws diagrams only when their colours change | 0.7.0 (#32) | Port, with the reader files (step 2). It is the "For the desktop" row of the efficiency review. |
| Linux stops sending each theme change back to the page | 0.7.0 (#31) | Port (step 3). The Android app sends a chosen theme back too. It will save the theme and not answer. |
| Launch time workflow also measures memory with an 8 MiB file | 0.7.0 | Skip. Windows tooling; the budgets job measures the Android builds. |
| A document without an outline gets the full column from 1180 px wide | 0.7.1 (#35) | Port, with the reader files (step 2). It shows on tablets in landscape and other screens 1180 px wide or more. Checked on a tablet emulator in landscape. |
| Simplified Chinese interface and a Language choice: System, English, 简体中文 | 0.8.0 (#40) | Port (step 4). See below. |
| Chinese file dialog and start-up error boxes on Windows | 0.8.0 (#40) | Skip. Android's file picker is the system's and follows the phone's language. |
| A README section in 简体中文 | 0.8.0 (#40) | Skip. It would need new Chinese text about the Android app, and only desktop wording is used. |
| The Microsoft Store lists the app as LeanMark Markdown Viewer | 0.8.0 (#41) | Skip. The Android app name, package id and launcher label stay LeanMark. The maintainer changes the Google Play listing. |
| Website and README pages (#38, #39) | after 0.7.1 | Skip. Desktop website. |
| Build provenance attestations for release files | after 0.8.0 (#46) | Port (step 5). |

### Simplified Chinese on Android

- The reader page: the desktop's English and Chinese tables in reader.js,
  unchanged. The app opens `reader.html?lang=en` or `?lang=zh-CN`, so the
  first paint is already in the right language, and the host message names
  the saved setting and the system's language, which shows the Language
  group in the settings sheet.
- The strings android-host.js adds (the settings button's name, the "On
  this page" button, sheet title and close button) use the desktop's keys
  (`settings.title`, `outline.title`, `close.label`), so the page translates
  them with the rest.
- The app's own text (status and error messages, the name of shared text):
  Android string resources. `values/strings.xml` is English;
  `values-zh-rCN/strings.xml` has only the strings whose English the desktop
  translates, with the desktop's Chinese. Android uses zh-rCN for zh-CN,
  zh-SG, zh-Hans and a bare zh, and English for Traditional Chinese
  (zh-TW, zh-HK, zh-MO, zh-Hant), as the desktop does. A JVM test checks
  each Chinese string against the desktop tables, and lists the English
  strings with no desktop translation.
- Messages from the C++ core (for example "This file is not valid UTF-8")
  are the desktop's English sentences; the page translates them as on the
  desktop.
- The setting: System, English or 简体中文, saved as `language` beside the
  theme. A missing or unknown value gives System, so settings from 0.2.0
  follow the phone and an English phone sees no change. System follows the
  language Android picks for the app, including a per-app language on
  Android 13 and later.

### Steps

Each step is its own pull request: failing tests first, then the change,
merged when CI is green. This file is updated with every merge.

1. This plan.
2. Reader files and core from desktop tag v0.8.0 with
   `scripts/update-reader-assets.sh`. The desktop pins the same Mermaid
   (11.16.1) and fonts (5.3.0), so those files stay. Tests first: a document
   without an outline gets the Narrow, Wide and Full columns, centred, on a
   page 1300 px wide, and on a tablet emulator in landscape. CI gets a
   tablet emulator job (`pixel_tablet`, API 34) for the wide-screen tests.
   The budgets job gives theme switch, open time and memory against main.
3. Stop sending a chosen theme back to the page, with the theme switch
   timed before and after.
4. Simplified Chinese interface, as above, with emulator tests: open through
   `ACTION_VIEW` with a `content://` URI in each language, the sheet's
   Language choice saved and used on the next start, rotation, a corrupt
   file and a file over the size limit with their messages in Chinese, and
   0.2.0 settings on an English phone.
5. Build provenance attestations: `release.yml` gives its job `id-token:
   write` and `attestations: write`, and runs
   `actions/attest-build-provenance` v4.2.2 (pinned to
   4d101475d8b20a2381f78447822ac1eab6504dd8) on the APK and the bundle
   after they are built, checked and hashed, before they are attached to
   the release. The README says how to check a download with
   `gh attestation verify` and that this is not code signing.
6. Version 0.3.0 (versionCode 5): `CHANGELOG.md`, README, the F-Droid
   changelog `5.txt` and `docs/releases/v0.3.0.md`. This session cannot
   push tags, so the tag, the release and the "Release files" and "Play
   bundle" runs are left for the maintainer.

Every change keeps the stack (Kotlin, classic Views, WebView), adds no
library to the app, and keeps the app without permissions.

## Desktop features the app lacks

Older desktop features the app still lacks, and why:

| Desktop feature | Why not on Android |
| --- | --- |
| Tabs (0.3.0) | One document per screen is the Android pattern; recent apps switch between them. |
| Images next to the file and links to other local files | A shared file comes without access to its folder. |
| Watching the file while it is open | The app checks the file's size and time when it comes back to the front, and reloads if they changed. |
| Installer, file associations, winget, Scoop, Chocolatey, Microsoft Store | Windows only. Android uses the open-with filters and Google Play. |
| macOS menu shortcuts | macOS only. |

## Efficiency review

Method: release builds in the budgets job on an API 34 emulator (x86_64,
4 cores, SwiftShader, no GPU), main and the branch measured the same way in
turns, with an empty app's start time subtracted. The emulator has no GPU,
so jank and start times there are not the phone budget; they compare builds.
Since PR #16 the job also times page work on large.md (1 MiB, 11 Mermaid
diagrams) with keys as from a hardware keyboard: the page measures from the
key to the result on screen, and the app logs it under `LeanMarkTiming`.
Sizes come from the build job.

Findings. Numbers are from run 41981714168 (PR #16) unless a PR is named.

| Place | What it costs | Measured | Proposed fix | Status |
| --- | --- | ---: | --- | --- |
| Native library (`CMakeLists.txt`) | The C++ runtime exported 1,975 symbols, so the linker kept all of its code | APK 4,103,101 bytes; arm64 `.so` 1,113,648 bytes | Export only the JNI entry points (version script) | Fixed in #17: APK 2,253,125 bytes, arm64 `.so` 411,128, arm64 download 1,497,097 to 1,294,523 |
| APK (`build.gradle.kts`) | Kotlin metadata files nothing reads | 13,728 bytes | Leave them out of packaging | Fixed in #18 |
| Theme switch (`reader.js`) | Every Mermaid diagram is drawn again in the new colours, and again when the app sends the theme back | 5,228 ms on large.md (11 diagrams) | Desktop 0.7.0 skips the redraw when the diagram colours stay the same | Fixed with the v0.8.0 reader files in #31: 9,849 to 5,271 ms and 8,541 to 4,112 ms (run 44313165483). #34 stops the answer |
| Zoom (`WebSettings.textZoom`) | Enlarges the toolbar too and lays the whole page out again | 786 ms per step on large.md | The reader zooms only the document (desktop 0.6.0) | Replaced in #19: 1,405 to 1,144 ms per step (run 41987196578) |
| Dark mode switch (manifest `configChanges`) | Android recreates the activity: the file is read, parsed and drawn again | 1,245 ms to drawn on large.md, against 167 ms for a rotation | Handle `uiMode` in the activity | Fixed in #28: first frame 1,369 to 1,198 ms, diagrams 4,550 to 3,228 ms, position kept |
| Opening large.md in the page | Mermaid draws 11 diagrams after the text is on screen | Text drawn 1,349 ms after creation; diagrams done 3,561 ms after the document arrives | Desktop reader code (Mermaid). The text is readable before the diagrams | No change |
| WebView renderer memory | DOM of a 1 MiB document plus Mermaid | 314,661 KB PSS after large.md | Desktop reader code | No change |
| Open: port posted in `onPageFinished` | The document waits for the page's load event | Load event 15 ms after DOMContentLoaded (292 and 277 ms) | Posting the port earlier would save at most 15 ms | No change |
| Open: provider queries and file read (`displayName`, `querySize`, `stampOf`) | Four content provider queries per open | File read and parsed 65 to 66 ms after creation for simple.md, 60 ms for large.md, about 400 ms before the page is ready | They run on the worker while the WebView starts, so they do not delay the first page | No change |
| Open: Java copies (`readLimited`, `load`, `HostMessages.document`) | A second copy of the file, and the rendered HTML held twice as UTF-16 text until it is sent | Java allocations up to the first draw: 13,634 KB for large.md against 3,937 KB for simple.md (run 41983948818); Java heap 1,328 KB PSS afterwards | One copy fewer of each | Fixed in #21 (13,461 to 12,350 KB) and #22 (13,823 to 10,111 KB) |
| Find (`reader.js`) | Search over the whole article after a 120 ms pause | 323 ms on large.md, last key to count | Desktop reader code | No change |
| Rotation | Handled without a new activity | 167 ms from resize to drawn on large.md | None | No change |
| Scrolling | Reading progress once per frame (desktop 0.4.0) | 81% janky frames over 10 swipes on base and branch alike (software GPU) | Needs a phone with a GPU to judge | Phone test |
| Dead code | `MarkdownCore.normalizeZoom` was never called, so a bad saved zoom was used as is; the desktop file helpers in the core | The file helpers are no longer in the library after #17 | Use `normalizeZoom` for the saved zoom | Fixed in the 0.6.0 port |
| Dependencies | None in the app besides the Kotlin standard library, which R8 shrinks to a 52,512-byte `classes.dex`. Test only: JUnit, org.json, AndroidX Test | | None | No change |

"For the maintainer to decide" rows are proposals: they change behaviour or
need a phone to verify, so they are not clear wins.

## Remaining

- The phone test below, on real hardware.
- Play Console setup and the closed test (see `store/closed-test.md`);
  these need the maintainer's account.

## Known gaps

- The tablet emulator job runs only `WideLayoutTest`; the other tests
  assume a phone. On that tablet Android 14 letterboxes the app when it
  asks for portrait, so the test's portrait page is 463 px wide.
- The Chinese, Japanese and Russian text has not been reviewed by a native
  speaker, as on the desktop, which checked its Japanese by
  back-translation. Traditional Chinese keeps English. The twelve app
  strings listed under Done stay English in a Chinese or Japanese
  interface, and text inside Mermaid diagrams, the store texts, the
  fastlane texts and the site are English.
- The per-app language test needs Android 13, so it runs on API 34 only.
- `NightModeTest.theNewColoursAreOnScreenBeforeTheDiagramsAreDrawnAgain`
  checks that the new colours show in less than half the time the
  diagrams take to be drawn again. The test came with PR #28 and was
  already in v0.3.0. On the API 34 emulator it failed three times on
  timing alone, with no change to that code, and passed on the next run:
  - 281 against 558 ms, PR #42:
    https://github.com/abooodbah/leanmark-android/actions/runs/49543189744/job/152537499235
  - 312 against 560 ms, PR #44:
    https://github.com/abooodbah/leanmark-android/actions/runs/49597225258/job/152730389516
  - 312 against 586 ms, PR #53:
    https://github.com/abooodbah/leanmark-android/actions/runs/49639288384/job/152881460711

  The limit stays as it is for 0.4.0, and a timing failure of this test
  is run again. A fix that keeps what the test checks can come after the
  release.

- On a phone held upright the three text widths look the same: the screen
  is narrower than the 720 px column. They differ in landscape, on tablets
  and when zoomed out.
- With the settings sheet open at a zoom under 75%, the page uses its
  compact layout, because the desktop reader counts the sheet's full width
  as taken.
- WebView 69 (Android 8 images) lays out the sheet's radio buttons one per
  line; it has no flex layout for fieldsets.

- Images next to the Markdown file and links to other local Markdown files
  are not shown: a shared file comes without access to its folder.
- WebView 69 to 104 shows no match count in Find; Enter still finds the
  next match. Mermaid needs WebView 94.
- The WebView renderer uses about 310 to 325 MB after a 1 MiB document with
  11 Mermaid diagrams.
- The statically linked C++ runtime is 129,778 of the arm64 library's
  411,128 bytes; most of the rest is md4c and its entity table.
- The emulator has no GPU, so start time and jank from CI are not the
  budget check, and in some runs the scrolling measure did not register
  frames at all. Cold starts of simple.md on the API 34 emulator fall in
  two groups, about 900 and about 1,550 ms, for main and branch alike, so
  a median of 9 can move by 500 ms between runs of the same code (PR #42).
- Front matter has no emulator test: no desktop fixture has it. The
  desktop core's `TestFrontMatter`, run in CI on the shipped core, covers
  it.
- highlight.js's common build has no PowerShell, so PowerShell blocks stay
  plain, as on the desktop.
- large.md (1 MiB, 99 coloured blocks) after a cold start, six budgets
  runs of PR #42: medians of 3 went 1,953 to 2,458, 3,171 to 3,086,
  3,258 to 3,918, 3,376 to 2,813, 2,540 to 1,511 and 3,300 to 3,368 ms;
  over the 18 rounds 3,163 ms for main and 2,996 for the branch. The
  page's own render step was 5%, 7%, 15% and 2% longer in four runs and
  6% and 1% shorter in two. The same reader in headless Chrome on a
  desktop CPU, unthrottled, opening large.md with highlight.js served
  and then refused (two rounds of five, medians): colouring takes 35 to
  50 ms of script, and the renderer spends 60 to 200 ms more outside
  script, where style, layout and paint are counted. Callouts,
  footnotes, code blocks and math take about 10 ms of script. When that
  work lands before the first frame, the document is drawn later. It is
  in the desktop's reader.js, which the app ships unchanged.
- simple.md drawn after a cold start falls into a fast and a slow group
  on the API 34 emulator, for main and branch alike. Over the six
  budgets runs of PR #42 (54 starts each) the fast group's median was
  1,023 ms for main and 1,026 for the branch, and the slow group's 1,840
  and 1,829. The slow group took 16 of main's starts and 19 of the
  branch's, 0 to 5 of 9 per run, so the median of 9 moved from 936 to
  1,496 and from 1,047 to 1,798 ms in two runs, and by 2% up, 1% down,
  11% down and 4% down in the other four. The time that moves is the
  wait for the WebView's visual state callback after the document is
  sent; the page's own time from the document to the screen was the same
  (741 and 757 ms in run 49543189744). Before PR #45 the branch was
  always measured second in each round; PR #45 flips the order every
  round. The phone test below is the check.
- For scale: PR #43 does not change opening a file and ships the same
  reader on both sides, and its budgets run (49558658908) still measured
  simple.md drawn 919 to 1,019 ms and large.md 1,968 to 3,006 ms, with
  the page's own render step for large.md at 5,066 and 4,967 ms.

## Measured numbers

After 0.4.0, with reading positions and Russian, against main (c517a4d) on
an API 34 emulator (WebView 113, SwiftShader, no GPU).

What is on the screen, from screen captures about every 210 ms
(`scripts/measure-on-screen.sh`), in ms from the start command. 16 rounds,
each entry four times in each position. "Main again" is the same build once
more, so its distance from "Main" is noise. Medians with the lowest and
highest:

| On the screen | Main | Main again | Branch |
| --- | ---: | ---: | ---: |
| simple.md, first text | 2,635 (2,340 to 3,040) | 2,860 (2,280 to 3,140) | 2,770 (2,380 to 3,020) |
| simple.md, nothing changes any more | 2,725 (2,340 to 3,210) | 2,860 (2,280 to 3,140) | 2,805 (2,380 to 3,110) |
| large.md at its top, first text | 5,220 (4,310 to 5,900) | 5,360 (4,190 to 6,060) | 5,350 (4,240 to 5,770) |
| large.md at its top, nothing changes any more | 5,425 (4,310 to 5,910) | 5,360 (4,310 to 6,060) | 5,350 (4,240 to 5,770) |
| large.md with a diagram on the first screen, diagram there and nothing changes any more | 10,890 (10,110 to 11,500) | 10,620 (9,890 to 11,180) | 9,535 (9,020 to 10,460) |

Runs 52773052493 (simple.md and large.md) and 52780416664 (the diagram, where
the branch was timed twice: 9,535 and 9,540 ms).

- Diagrams are on the screen 11.2% sooner in a large document: 10,740 to
  9,540 ms with both entries of each build taken together. The branch was
  sooner in all 16 rounds.
- The first text is not on the screen sooner, in either file.
- Opened at a remembered place, large.md shows its text after 4,720 ms (3,610
  to 5,210). That is another passage than main's top of the file, so it says
  what a reader gets and not that the code is faster. The passage stays where
  it is; it moves by about a pixel, and the scroll bar with it, when the
  diagrams above it are done (9,695 ms).
- In both builds the first text of large.md comes about a second later when
  the start page was not painted before it, which was so in more than half of
  the starts. The first frame of a process seems to be slow on this emulator.

What the app reports itself (`scripts/measure.sh`, run 52749226359). The
branch opened large.md at a remembered place and main at the top:

| Measure | Main | Branch |
| --- | ---: | ---: |
| simple.md drawn after a cold start (ms, 90 starts) | 1,047 (876 to 1,931) | 1,064 (879 to 1,915) |
| large.md drawn after a cold start (ms, 12 starts) | 2,885 (2,197 to 3,311) | 2,390 (2,021 to 3,009) |
| large.md complete, diagrams drawn (ms, 12 starts) | 5,999 (5,739 to 6,532) | 5,326 (5,231 to 5,722) |
| Total PSS after large.md, app and renderer (KB) | 406,015 | 355,335 |
| Release APK, all ABIs (bytes) | 2,687,638 | 2,726,282 |

The screen does not confirm the 17% in the second row: WebView calls a page
drawn before the emulator has painted it, and the two builds showed different
places. It does confirm the third row. Memory is 12.5% less.

Tried and dropped: loading the WebView's code on a thread of its own when the
process starts. simple.md took 1,092 ms without it and 1,121 ms with it (run
52737922363).

Opening a file asks its provider once, for name, size and time together. It
was four queries before.

0.4.0 against v0.3.0, from the budgets job on an API 34 emulator
(pixel_6 profile, SwiftShader, no GPU), release builds measured in turns
with the order flipped every round, draft #48, run 49607654802, attempts
1 and 2. The 0.4.0 side is d9c23b2, the code of 0.4.0 but the version.
Sizes for 0.4.0 from the build job of #47's last run (49607611357), for
0.3.0 from main at the time (run 47102066287).

| Measure | 0.3.0 | 0.4.0 |
| --- | ---: | ---: |
| Release APK, all ABIs (bytes) | 2,261,389 | 2,687,638 |
| KaTeX's script, stylesheet and fonts in the APK (bytes) | none | 340,009 |
| highlight.js in the APK (bytes) | none | 43,620 |
| Release bundle (bytes) | 2,075,510 | 2,501,053 |
| What Play delivers to an arm64-v8a phone (bytes) | 1,625,706 installed, 1,305,737 download | 2,036,823 installed, 1,709,989 download |
| simple.md first frame after a cold start (ms, median of 18) | 738, 765 | 769, 765 |
| simple.md drawn after a cold start (ms, median of 18) | 1,015, 1,022 | 1,017, 1,031 |
| simple.md drawn minus the empty app's first frame (ms) | 388, 398 | 390, 407 |
| large.md drawn after a cold start (ms, median of 6) | 3,119, 3,065 | 3,228, 3,383 |
| Total PSS after large.md, app and renderer (KB, median of 6) | 402,199, 400,507 | 404,047, 405,080 |
| WebView renderer PSS after large.md (KB, median of 6) | 326,438, 325,409 | 328,630, 329,438 |
| Janky frames over 10 swipes (software GPU) | 93.22%, 92.66% | 93.79%, 92.13% |
| Theme switch on large.md, key to drawn (ms, median of 5) | 5,700, 5,323 | 6,415, 5,460 |
| Rotation on large.md (ms) | 235, 201 | 220, 232 |

Over both attempts together, simple.md drawn was 1,020.5 ms for 0.3.0
and 1,023.5 for 0.4.0 (36 starts each), and large.md drawn 3,065 and
3,267 ms (12 rounds each, 6.6% more; see Known gaps). Start time, open
time, rotation and jank move by more than these differences between runs
of the same build on this emulator. The phone budget needs a real phone.

After the version bump, the release commit itself (ec44765, the one to be
tagged v0.4.0) against v0.3.0, in one more run on one runner: draft #51,
run 49620065140. The tag could not be created from this session, so the
head was that commit on a branch. This runner was slower: the empty app
took 744 ms to its first frame. Sizes for 0.4.0 from that run's build
job, for 0.3.0 from main run 47102066287.

| Measure | 0.3.0 | 0.4.0 (ec44765) |
| --- | ---: | ---: |
| Release APK, all ABIs (bytes) | 2,261,389 | 2,687,638 |
| Release bundle (bytes) | 2,075,510 | 2,501,051 |
| arm64-v8a phone, installed (bytes) | 1,625,706 | 2,036,823 |
| arm64-v8a phone, download (bytes) | 1,305,737 | 1,710,005 |
| KaTeX's script, stylesheet and fonts (bytes) | none | 340,009 |
| simple.md first frame after a cold start (ms, median of 18) | 957 | 922 |
| simple.md drawn after a cold start (ms, median of 18) | 1,327 | 1,328 |
| simple.md drawn minus the empty app's first frame (ms) | 583 | 584 |
| large.md drawn after a cold start (ms, median of 6) | 3,510 | 3,395 |
| Total PSS after large.md, app and renderer (KB, median of 6) | 404,231 | 404,283 |
| Janky frames over 10 swipes (software GPU) | 96.10% | 93.83% |
| Theme switch on large.md, key to drawn (ms, median of 5) | 5,519 | 5,480 |
| Rotation on large.md (ms) | 210 | 214 |

The math files are 12.7% of the 0.4.0 APK and 80% of its growth since
0.3.0; on an arm64 phone they are in `base-master.apk` and make 16.7% of
the installed size. The arm64 install is `base-arm64_v8a.apk` (432,457
bytes, the native core) and `base-master.apk` (1,604,366).

Tests on main after #47 (a37c6b9): 49 JVM tests, the desktop core's test
program, 127 instrumented tests on API 34 (all pass), 127 on API 26 (118
pass, 9 skipped because they need WebView 94, Android 10 or Android
13), and 4
`WideLayoutTest` tests on the tablet emulator.

## Phone test

The emulator in CI has no GPU, so its start times and jank do not show what
a phone does. This is the check to run on a real phone. It takes about ten
minutes.

### Install

From the release page on GitHub, download onto the phone:

- `LeanMark-0.4.0.apk`: the release build (minified), signed with the
  release key. Use this one for timing.
- `LeanMark-0.4.0-debug.apk`: the debug build, for comparison only. It is
  slower by design.
- `empty-app.apk`: an app with one empty screen, for the start-time
  baseline with adb (it has no launcher icon).
- `LeanMark-0.4.0-phone-test-files.zip`: the files below. Unzip it into
  Downloads.

Open the APK from the browser's downloads or the Files app and allow the
install when Android asks. The release and debug APKs are signed with
different keys, so uninstall one before installing the other. To check a
download, compare it with its `.sha256` file.

### Start time

1. Settings > Apps > LeanMark > Force stop.
2. Start a screen recording (Quick Settings > Screen record), then in the
   Files app tap `simple.md` in Downloads and choose LeanMark.
3. Stop the recording when the text appears. Step through the recording frame
   by frame and note the time from the tap to the text on screen.
4. Repeat steps 1 to 3 three times and keep the middle value.
5. Do the same with an app that does very little (for example the
   Calculator), and subtract its time: that difference is the number the
   budget means. The budget is under 1 second.

With a computer and adb the system measures it:

```sh
# Start from the launcher icon to the first frame (TotalTime, in ms):
adb shell am force-stop io.github.abooodbah.leanmark
adb shell am start-activity -W -n io.github.abooodbah.leanmark/.MainActivity

# Opening simple.md: force-stop, clear the log, open the file from the
# Files app as in step 2, then read the time the app reports when the
# content is on screen:
adb shell am force-stop io.github.abooodbah.leanmark
adb logcat -c
adb logcat -d | grep "Fully drawn io.github.abooodbah.leanmark"
```

For the baseline, install `empty-app.apk` from the same release (one
empty screen, no libraries; the same app CI subtracts) and time it the same
way:

```sh
adb install empty-app.apk
adb shell am force-stop io.github.abooodbah.leanmark.baseline
adb shell am start-activity -W -n io.github.abooodbah.leanmark.baseline/.EmptyActivity
```

### Scrolling

1. Settings > System > Developer options > Profile HWUI rendering > On
   screen as bars. (Developer options appear after tapping Build number
   seven times in Settings > About phone.)
2. Open `large.md`. Scroll from the top to the end of large.md with quick flicks.
3. Note how often bars cross the green line, and whether anything stutters
   or shows blank areas.

With adb: `adb shell dumpsys gfxinfo io.github.abooodbah.leanmark reset`, scroll,
then `adb shell dumpsys gfxinfo io.github.abooodbah.leanmark` and note "Janky
frames" and "90th percentile".

### Memory

After scrolling `large.md`: `adb shell dumpsys meminfo io.github.abooodbah.leanmark`
(TOTAL PSS), and for the WebView renderer `adb shell dumpsys meminfo | grep -A40 "Total PSS by process" | grep sandboxed_process`.

### What to send back

Phone model, Android version, the three start times and the empty-app time,
what the scrolling bars looked like, and the memory numbers if you used adb.
