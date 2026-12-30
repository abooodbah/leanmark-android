#!/usr/bin/env bash
# Checks scripts/measure.sh without an emulator. A stand-in adb answers each
# call with output of the right shape and records the installs and the files
# opened. The builds must take turns with their order flipped every round,
# for the cold starts and for large.md, each large.md start must follow a
# warm-up start after the install, and the table must give each build's
# lowest and highest times and its medians when timed first and second.
#
#   bash scripts/test-measure.sh
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"

cat > "$work/bin/adb" <<'STUB'
#!/usr/bin/env bash
calls=$STUB_DIR/calls
case "$*" in
  "shell input keyevent KEYCODE_HOME") echo "home" >> "$calls" ;;
  "install "*) echo "install $(basename "${*: -1}" .apk)" >> "$calls" ;;
  *"am start-activity -W -n "*".baseline/"*) echo "TotalTime: 600" ;;
  *"am start-activity"*)
    echo "open $(grep -o 'fixtures/[^ ]*' <<<"$*" | cut -d/ -f2)" >> "$calls"
    echo "TotalTime: 800" ;;
  "logcat -d -v raw -s LeanMarkTiming:I")
    # One more timed piece of page work on every call, so each key press
    # the script waits for has its line.
    n=$(( $(cat "$STUB_DIR/n" 2>/dev/null || echo 0) + 1 )); echo "$n" > "$STUB_DIR/n"
    for _ in $(seq 0 "$n"); do printf 'page theme 400 ms\npage zoom 300 ms\npage width 200 ms\npage resize 150 ms\npage find 300 ms\n'; done
    printf 'phase document sent 700 ms\nphase drawn 1000 ms\npage render 500 ms\npage night 200 ms\npage scheme-diagrams 900 ms\nallocated 3800 KB by drawn\n' ;;
  "logcat -d") echo "Fully drawn io.github.abooodbah.leanmark/.MainActivity: +1s200ms" ;;
  "shell dumpsys meminfo io.github.abooodbah.leanmark") printf '  Java Heap: 1300\n  Native Heap: 22000\nTOTAL PSS: 70000 TOTAL RSS: 1\n' ;;
  "shell dumpsys meminfo") printf 'Total PSS by process:\n    330,000K: sandboxed_process0 (pid 1)\n\n' ;;
  "shell dumpsys window") echo "mCurrentFocus=Window{1 u0 io.github.abooodbah.leanmark/.MainActivity}" ;;
  "shell dumpsys gfxinfo io.github.abooodbah.leanmark") printf 'Total frames rendered: 180\nJanky frames: 160 (88.00%%)\n90th percentile: 110ms\n' ;;
esac
exit 0
STUB
printf '#!/bin/sh\nexit 0\n' > "$work/bin/sleep"
chmod +x "$work/bin/adb" "$work/bin/sleep"
for name in empty base branch; do echo "$name" > "$work/$name.apk"; done

STUB_DIR=$work PATH="$work/bin:$PATH" ROUNDS=2 STARTS_PER_ROUND=1 LARGE_ROUNDS=2 \
  bash "$here/measure.sh" empty="$work/empty.apk" base="$work/base.apk" branch="$work/branch.apk" \
  > "$work/table.md" 2> "$work/log"

calls=$(tr '\n' ' ' < "$work/calls")
failed=0
expect() {
  if [[ "$calls" != *"$2"* ]]; then
    echo "FAIL: $1"
    failed=1
  fi
}
row() {
  if ! grep -qE "^\| $1 \| [0-9][^|]* \| [0-9][^|]* \|$" "$work/table.md"; then
    echo "FAIL: no row with a number for each build: ${1//\\/}"
    failed=1
  fi
}

# Each build leaves a place in large.md first, before anything is timed.
expect "large.md: each build reads on and leaves with Home before the timed starts" \
  "install base open large.md home install branch open large.md home install base open simple.md "
# Cold starts: install, a warm-up start, then one timed start per round.
expect "cold starts: base then branch in round 1, branch then base in round 2" \
  "install base open simple.md open simple.md install branch open simple.md open simple.md install branch open simple.md open simple.md install base open simple.md open simple.md "
expect "large.md: base then branch in round 1, branch then base in round 2, each after a warm-up start" \
  "install base open simple.md open large.md install branch open simple.md open large.md install branch open simple.md open large.md install base open simple.md open large.md "
row "Cold start to document drawn, simple.md, lowest to highest \(ms\)"
row "The same, timed first in its round \(ms, median of 1\)"
row "The same, timed second in its round \(ms, median of 1\)"
row "large.md drawn after a cold start \(ms, median of 2\)"
row "large.md drawn after a cold start, lowest to highest \(ms\)"
row "large.md complete, diagrams drawn, from the activity's start \(ms, median of 2\)"
row "large.md complete, lowest to highest \(ms\)"
row "\*\*Total PSS, app and renderer\*\* \(KB, median of 2\)"

# Each build is timed first in half of the rounds only if they are even.
for name in ROUNDS LARGE_ROUNDS; do
  if ! grep -qE "^$name=\\\$\\{$name:-[0-9]*[02468]\\}$" "$here/measure.sh"; then
    echo "FAIL: $name does not default to an even number"
    failed=1
  fi
done

if [ "$failed" != 0 ]; then
  echo "Calls: $calls"
  cat "$work/table.md"
  exit 1
fi
echo "measure.sh: builds alternate in every round; the table has ranges and first and second medians."
