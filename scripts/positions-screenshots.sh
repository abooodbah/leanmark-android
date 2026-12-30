#!/usr/bin/env bash
# Captures the reading positions on a running emulator:
#
#   scripts/positions-screenshots.sh <folder>
#
# The folder holds before.apk, after.apk and fixtures.apk (the test APK, whose
# provider serves the document). For each app, in light and dark: the
# document where it was left, the same document opened again after the app was
# stopped, and the settings sheet. For the new app also the sheet in Russian
# on a screen 320 dp wide.
set -euo pipefail

PKG=io.github.abooodbah.leanmark
DOCUMENT=content://$PKG.fixtures/long-outline.md
folder=$1

show() {
  adb shell am force-stop "$PKG"
  adb shell am start-activity -W -n "$PKG/.MainActivity" -a android.intent.action.VIEW \
    -d "$DOCUMENT" -t text/markdown --grant-read-uri-permission >/dev/null
  sleep 8
}
capture() { adb exec-out screencap -p > "$folder/$1.png"; echo "captured $1"; }
# Ctrl+/ opens the settings, as on the desktop; the swipes go to its end.
settings() {
  adb shell input keycombination KEYCODE_CTRL_LEFT KEYCODE_SLASH
  sleep 2
  for _ in 1 2 3; do adb shell input swipe 540 1700 540 1000 300; sleep 1; done
}

adb install -r "$folder/fixtures.apk" >/dev/null
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 0900
demo battery -e level 100 -e plugged false
demo network -e wifi hide -e mobile hide -e airplane hide
demo notifications -e visible false

for build in before after; do
  adb uninstall "$PKG" >/dev/null 2>&1 || true
  adb install -r "$folder/$build.apk" >/dev/null
  for theme in light dark; do
    adb shell cmd uimode night "$([ "$theme" = dark ] && echo yes || echo no)"
    adb shell pm clear "$PKG" >/dev/null
    show
    for _ in 1 2 3 4 5; do adb shell input swipe 540 1500 540 500 300; sleep 1; done
    sleep 1
    capture "$build-left-$theme"
    adb shell input keyevent KEYCODE_HOME
    sleep 2
    show
    capture "$build-opened-again-$theme"
    settings
    capture "$build-settings-$theme"
  done
done

# 1080 px at 540 dpi is 320 dp.
adb shell wm density 540
adb shell cmd locale set-app-locales "$PKG" --locales ru
show
settings
capture "after-settings-russian-320dp-dark"
adb shell cmd uimode night no
show
capture "after-document-russian-320dp-light"
settings
capture "after-settings-russian-320dp-light"
adb shell wm density reset
