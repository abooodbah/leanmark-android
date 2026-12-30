#!/system/bin/sh
# Runs on the emulator, pushed there by measure-on-screen.sh: starts a file and
# takes screen captures until SECONDS have passed. Prints one line per capture:
# ms from the start command to the beginning of the capture, and the capture's
# checksum. One copy of every different picture is kept in FOLDER. Nothing here
# asks the app; it is what a person would see.
#
#   sh on-screen.sh PACKAGE URI TYPE SECONDS FOLDER

# Android's sh counts in 32 bits, too few for the ms of a date: the time since
# the emulator started, which has two decimals, does.
now() {
  read -r up _ < /proc/uptime
  echo $((${up%.*} * 1000 + 1${up#*.} * 10 - 1000))
}

rm -rf "$5"
mkdir -p "$5"
am force-stop "$1"
sleep 1
begun=$(now)
am start-activity -n "$1/.MainActivity" -a android.intent.action.VIEW -d "$2" -t "$3" \
  --grant-read-uri-permission >/dev/null 2>&1 &
at=0
while [ "$at" -le $(($4 * 1000)) ]; do
  at=$(($(now) - begun))
  screencap > "$5/now"
  sum=$(md5sum < "$5/now" | cut -c1-12)
  [ -f "$5/$sum" ] || mv "$5/now" "$5/$sum"
  echo "$at $sum"
  sleep 0.03
done
rm -f "$5/now"
