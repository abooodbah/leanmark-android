#!/usr/bin/env bash
# Times when a document is on the screen of a running emulator, from screen
# captures and not from what the app reports:
#
#   scripts/measure-on-screen.sh BASE_APK BRANCH_APK FOLDER
#
# Each round starts simple.md, the large document, and the large document with
# a diagram on its first screen (FILES) cold, with four entries:
#   base          the base build, large document at its top
#   base-again    the same build once more; its distance from "base" is noise
#   branch        the new build, large document at its top
#   branch-place  the new build, large document where it was left before
# The order changes every round. In four rounds each entry is once in each
# position and comes once after each other entry. The raw times go to
# FOLDER/captures.txt and scripts/on-screen-times.py reads them.
set -euo pipefail

PKG=io.github.abooodbah.leanmark
FIXTURES=content://$PKG.fixtures
ON_DEVICE=/data/local/tmp/on-screen
here=$(cd "$(dirname "$0")" && pwd)
base=$1 branch=$2 folder=$3
ROUNDS=${ROUNDS:-16}
SIMPLE_SECONDS=${SIMPLE_SECONDS:-7}
LARGE_SECONDS=${LARGE_SECONDS:-14}
FILES=${FILES:-simple large diagram}
if (( ROUNDS % 4 )); then echo "ROUNDS must be a multiple of 4." >&2; exit 1; fi

ORDERS=(
  "base base-again branch-place branch"
  "base-again branch base branch-place"
  "branch branch-place base-again base"
  "branch-place base branch base-again"
)

install() {
  case "$1" in
    base*) adb install -r -d "$base" >/dev/null ;;
    *) adb install -r -d "$branch" >/dev/null ;;
  esac
}

# start ROUND ENTRY NAME FILE SECONDS: one cold start, its captures and pictures.
start() {
  local captures
  captures=$(adb shell sh /data/local/tmp/on-screen.sh "$PKG" "$FIXTURES/$4" text/markdown "$5" "$ON_DEVICE" | tr -d '\r')
  rm -rf "$folder/pictures"
  adb pull "$ON_DEVICE" "$folder/pictures" >/dev/null
  { echo "start $1 $2 $3"; echo "$captures"; } > "$folder/start.txt"
  python3 "$here/on-screen-times.py" start "$folder" | tee -a "$folder/captures.txt" >&2
}

mkdir -p "$folder"
: > "$folder/captures.txt"
adb push "$here/on-screen.sh" /data/local/tmp/on-screen.sh >/dev/null
# A still status bar: the clock would count as a change.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

# The new build reads far into large.md and leaves with Home. large-top.md is
# the same text under a name that is never scrolled, so it has no place.
install branch
adb shell am start-activity -W -n "$PKG/.MainActivity" -a android.intent.action.VIEW \
  -d "$FIXTURES/large.md" -t text/markdown --grant-read-uri-permission >/dev/null
sleep 25
adb shell input keyevent KEYCODE_MOVE_END
sleep 2
for _ in 1 2 3; do adb shell input swipe 540 700 540 1700 250; sleep 1; done
adb shell input keyevent KEYCODE_HOME
sleep 2

for round in $(seq 1 "$ROUNDS"); do
  for entry in ${ORDERS[$(((round - 1) % 4))]}; do
    install "$entry"
    # Warm-up after the install, not timed.
    adb shell am start-activity -W -n "$PKG/.MainActivity" -a android.intent.action.VIEW \
      -d "$FIXTURES/simple.md" -t text/markdown --grant-read-uri-permission >/dev/null
    sleep 3
    case "$entry" in branch-place) large=large.md ;; *) large=large-top.md ;; esac
    for file in $FILES; do
      case "$file" in
        simple) start "$round" "$entry" simple.md simple.md "$SIMPLE_SECONDS" ;;
        large) start "$round" "$entry" large.md "$large" "$LARGE_SECONDS" ;;
        # No place is left in this one, so both branch entries are the same.
        diagram) start "$round" "$entry" large-diagram.md large-diagram.md "$LARGE_SECONDS" ;;
      esac
    done
  done
done
python3 "$here/on-screen-times.py" table "$folder/captures.txt"
