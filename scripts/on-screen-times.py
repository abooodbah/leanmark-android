"""Reads the screen captures of scripts/measure-on-screen.sh.

    python3 scripts/on-screen-times.py start FOLDER       one start, after its captures
    python3 scripts/on-screen-times.py table CAPTURES     the medians of all starts

Three times per start, each the beginning of a capture:
  toolbar  the first capture with anything in the toolbar. Earlier than text
           when the start page was painted before the document.
  text     the first capture that shows the document's text. A capture shows
           it when at least half of the ink of the settled page, below the
           toolbar, has ink in the same place. The start page, which WebView can
           show before the document arrives, does not count.
  settled  the first capture from which nothing below the status bar changes
           until the captures end. NA when it still changed in the last second.
"""

import base64
import io
import pathlib
import re
import statistics
import sys

STATUS_BAR = 63  # px at the 420 dpi of the pixel_6 profile; the toolbar ends above 230.
TOOLBAR = 230
NAVIGATION = 126
ENTRIES = ("base", "base-again", "branch", "branch-place")


def picture(path):
    import numpy
    data = path.read_bytes()
    width, height = (int.from_bytes(data[at:at + 4], "little") for at in (0, 4))
    return numpy.frombuffer(data, numpy.uint8, offset=16).reshape(height, width, 4)[:, :, :3]


def ink(image, top=TOOLBAR, bottom=-NAVIGATION):
    """Where a part of the picture, by default the page below the toolbar, differs from its background."""
    import numpy
    page = image[top:bottom].astype(numpy.int16)
    background = numpy.median(page.reshape(-1, 3), axis=0)
    return (abs(page - background) > 60).any(axis=2)


def times(captures, share, same):
    """(text, settled) of [(ms, name)]; share and same compare a name with the last one."""
    text = next((at for at, name in captures if share[name] >= 0.5), None)
    settled = None
    for at, name in reversed(captures):
        if not same[name]:
            break
        settled = at
    if settled is not None and captures[-1][0] - settled < 1000:
        settled = None
    return text, settled


def start(folder):
    lines = (folder / "start.txt").read_text().split("\n")
    captures = [(int(at), name) for at, name in (line.split() for line in lines[1:] if re.match(r"^\d+ \w+$", line))]
    pictures = {name: picture(folder / "pictures" / name) for name in {name for _, name in captures}}
    last = pictures[captures[-1][1]]
    page = ink(last)
    bar = ink(last, STATUS_BAR, TOOLBAR)
    share, same, tools = {}, {}, {}
    for name, image in pictures.items():
        if image.shape != last.shape:
            share[name], same[name], tools[name] = 0, False, 0
            continue
        share[name] = (ink(image) & page).sum() / max(1, page.sum())
        tools[name] = (ink(image, STATUS_BAR, TOOLBAR) & bar).sum() / max(1, bar.sum())
        same[name] = bool((image[STATUS_BAR:] == last[STATUS_BAR:]).all())
    text, settled = times(captures, share, same)
    toolbar = next((at for at, name in captures if tools[name] >= 0.5), None)
    gap = statistics.median(b[0] - a[0] for a, b in zip(captures, captures[1:]))
    print(f"{lines[0]} toolbar {toolbar or 'NA'} text {text or 'NA'} settled {settled or 'NA'} every {gap:.0f} pictures {len(pictures)}")
    seen, path = set(), []
    for at, name in captures:
        if name not in seen:
            seen.add(name)
            path.append(f"{at}:{share[name]:.2f}")
    print("  " + " ".join(path))
    # The pictures of the first four rounds' first starts, to check by eye.
    if lines[0].split()[1] in ("1",):
        from PIL import Image
        order = list(dict.fromkeys(name for _, name in captures))[-10:]
        sheet = Image.new("RGB", (190 * len(order), 420), "red")
        for index, name in enumerate(order):
            sheet.paste(Image.fromarray(pictures[name]).resize((186, 413)), (190 * index, 0))
        out = io.BytesIO()
        sheet.save(out, "PNG", optimize=True)
        encoded = base64.b64encode(out.getvalue()).decode()
        (folder / ("-".join(lines[0].split()[2:]) + ".b64")).write_text(encoded)


def table(path):
    found = {}
    for line in path.read_text().split("\n"):
        match = re.match(r"start (\d+) (\S+) (\S+) toolbar (\S+) text (\S+) settled (\S+) every (\d+)", line)
        if match:
            _, entry, name, toolbar, text, settled, gap = match.groups()
            for what, value in (("toolbar", toolbar), ("text", text), ("settled", settled), ("gap", gap)):
                found.setdefault((name, what), {}).setdefault(entry, []).append(None if value == "NA" else int(value))
    print("| On the screen, ms from the start command: median (lowest to highest) | " + " | ".join(ENTRIES) + " |")
    print("| --- |" + " ---: |" * len(ENTRIES))
    names = {"toolbar": "toolbar", "text": "first text of the document", "settled": "nothing changes any more", "gap": "time between captures"}
    for (name, what), entries in found.items():
        # The diagram moves the text below it down, so nothing matches the
        # settled page before the diagram is there: only that time counts.
        if "diagram" in name and what in ("toolbar", "text"):
            continue
        cells = []
        for entry in ENTRIES:
            values = [value for value in entries.get(entry, []) if value is not None]
            missing = len(entries.get(entry, [])) - len(values)
            cells.append((f"{statistics.median(values):.0f} ({min(values)} to {max(values)}), n={len(values)}" if values else "NA")
                         + (f", {missing} missing" if missing else ""))
        print(f"| {name}, {names[what]} | " + " | ".join(cells) + " |")
        if what == "text":
            cells = []
            for entry in ENTRIES:
                pairs = list(zip(entries.get(entry, []), found[(name, "toolbar")].get(entry, [])))
                cells.append(f"{sum(1 for text, toolbar in pairs if text and toolbar and toolbar < text)} of {len(pairs)}")
            print(f"| {name}, starts with the start page first | " + " | ".join(cells) + " |")


if __name__ == "__main__":
    {"start": start, "table": table}[sys.argv[1]](pathlib.Path(sys.argv[2]))
