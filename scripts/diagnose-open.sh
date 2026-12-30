#!/usr/bin/env bash
# For each debug build in FOLDER/debug: large-top.md cold three times, with
# the screen captures and then the page's own record of the open.
set -euo pipefail
PKG=io.github.abooodbah.leanmark
here=$(cd "$(dirname "$0")" && pwd)
folder=$1
adb push "$here/on-screen.sh" /data/local/tmp/on-screen.sh >/dev/null
for turn in 1 2 3; do
  for apk in "$folder"/debug/*.apk; do
    name=$(basename "$apk" .apk)
    adb install -r -d "$apk" >/dev/null
    adb shell am start-activity -W -n "$PKG/.MainActivity" -a android.intent.action.VIEW \
      -d "content://$PKG.fixtures/simple.md" -t text/markdown --grant-read-uri-permission >/dev/null
    sleep 3
    adb logcat -c
    captures=$(adb shell sh /data/local/tmp/on-screen.sh "$PKG" "content://$PKG.fixtures/large-top.md" text/markdown 14 /data/local/tmp/on-screen | tr -d '\r')
    rm -rf "$folder/pictures"
    adb pull /data/local/tmp/on-screen "$folder/pictures" >/dev/null
    { echo "start 9$turn $name large.md"; echo "$captures"; } > "$folder/start.txt"
    python3 "$here/on-screen-times.py" start "$folder"
    adb logcat -d -v raw -s LeanMarkTiming:I | grep -E "^(phase|page)" | tr '\n' ';' || true
    echo
    python3 "$here/page-timeline.py" "$PKG" || true
  done
done
