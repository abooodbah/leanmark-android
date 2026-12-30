#!/usr/bin/env bash
# Checks scripts/measure-on-screen.sh without an emulator, with a stand-in
# adb: every entry is timed once in each position and once after each other
# entry in four rounds, with its own build and file; and on-screen-times.py
# takes the first capture with the document's text, not the start page, and
# the capture after which nothing changes.
#
#   bash scripts/test-on-screen.sh        needs python3 with numpy and Pillow
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"
cat > "$work/bin/adb" <<'STUB'
#!/usr/bin/env bash
case "$*" in
  "install "*) echo "install $(basename "${*: -1}" .apk)" >> "$STUB_DIR/calls" ;;
  "shell sh "*) echo "time $(grep -o 'fixtures/[^ ]*' <<<"$*" | cut -d/ -f2)" >> "$STUB_DIR/calls"
    printf '100 blank\n200 start\n300 blank\n400 text\n500 more\n600 text\n700 last\n1300 last\n1800 last\n' ;;
  "pull "*) mkdir -p "${*: -1}"; cp "$STUB_DIR"/pictures/* "${*: -1}/" ;;
esac
exit 0
STUB
printf '#!/bin/sh\nexit 0\n' > "$work/bin/sleep"
chmod +x "$work/bin/adb" "$work/bin/sleep"
mkdir "$work/pictures"
python3 - "$work/pictures" <<'PY'
import struct, sys
import numpy
def save(name, boxes, bar=0, tools=True):
    image = numpy.full((2400, 1080, 4), 250, numpy.uint8)
    image[:60] = bar  # The status bar, which does not count.
    for top, bottom, left, right in boxes:
        image[top:bottom, left:right] = 10
    if tools:
        image[100:200, 50:300] = 10  # The toolbar.
    open(sys.argv[1] + "/" + name, "wb").write(struct.pack("<4I", 1080, 2400, 1, 1) + image.tobytes())
text = [(400, 460, 50, 900), (600, 640, 50, 900)]
save("blank", [], tools=False)
save("start", [(480, 580, 50, 1000), (700, 760, 50, 800)])
save("text", text)
save("more", text + [(1500, 1600, 50, 60)])
save("last", text + [(1500, 1600, 50, 300)], bar=99)
PY
STUB_DIR=$work PATH="$work/bin:$PATH" ROUNDS=4 FILES="simple large" \
  bash "$here/measure-on-screen.sh" base.apk branch.apk "$work/out" > "$work/table.md" 2> "$work/log"

failed=0
fail() { echo "FAIL: $1"; failed=1; }
python3 - "$work" <<'PY' || failed=1
import collections, re, sys
work = sys.argv[1]
entries = ["base", "base-again", "branch", "branch-place"]
lines = open(work + "/out/captures.txt").read().split("\n")
large = [m.groups() for m in (re.match(r"start (\d+) (\S+) large.md ", line) for line in lines) if m]
rounds = collections.defaultdict(list)
for number, entry in large:
    rounds[number].append(entry)
bad = []
for position in range(4):
    if sorted(order[position] for order in rounds.values()) != sorted(entries):
        bad.append(f"position {position + 1} does not hold each entry once")
pairs = [pair for order in rounds.values() for pair in zip(order, order[1:])]
if len(set(pairs)) != 12:
    bad.append("an entry does not come once after each other entry")
calls = open(work + "/calls").read().split("\n")[1:]  # Without the install that leaves a place.
expected = []
for order in rounds.values():
    for entry in order:
        expected += ["install " + entry.split("-")[0], "time simple.md",
                     "time large.md" if entry == "branch-place" else "time large-top.md"]
if [call for call in calls if call] != expected:
    bad.append("a start used another build or file than its entry names")
if not all(" toolbar 200 text 400 settled 700 " in line for line in lines if line.startswith("start ")):
    bad.append("toolbar is not 200 ms, text is not 400 ms or settled is not 700 ms: " + lines[0])
for line in bad:
    print("FAIL: " + line)
sys.exit(bool(bad))
PY
grep -qF '| large.md, first text of the document | 400 (400 to 400), n=4 | 400 (400 to 400), n=4 | 400 (400 to 400), n=4 | 400 (400 to 400), n=4 |' "$work/table.md" || fail "the table lacks the medians"
grep -qF '| large.md, starts with the start page first | 4 of 4 | 4 of 4 | 4 of 4 | 4 of 4 |' "$work/table.md" || fail "the table does not count the start pages"
if [ "$failed" = 1 ]; then cat "$work/table.md" "$work/log"; exit 1; fi
echo "measure-on-screen.sh: every entry in every position, and the times are read right."
