"""Mutation check: changes one load-bearing line at a time, runs the tests
that should notice, records the first failing test, and restores the file.

    python3 scripts/mutations.py mutations/reader.json jvm
    python3 scripts/mutations.py mutations/reader.json device   # needs an emulator

Each entry names a file, an exact text to replace (it must occur once), the
replacement, and which suite should catch it: "jvm", "device", "core", the
desktop's core tests in native-tests/ built against the shipped copy of the
core, as CI runs them, or "script", a shell test named by the entry
("script": "scripts/test-measure.sh") whose failures are its "FAIL: " lines.
An entry may also name test classes ("tests":
["ThemeTest"]) to run only those, which keeps device runs short. The result
is a Markdown table on standard output."""

import json
import pathlib
import re
import subprocess
import sys
import xml.etree.ElementTree as ElementTree

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACKAGE = "io.github.abooodbah.leanmark"
SUITES = {
    "jvm": (["./gradlew", "--no-daemon", "-q", "testDebugUnitTest", "--rerun-tasks"],
            "app/build/test-results/testDebugUnitTest"),
    "device": (["./gradlew", "--no-daemon", "-q", ":app:connectedDebugAndroidTest"],
               "app/build/outputs/androidTest-results/connected"),
}
CORE_BUILD = ["bash", "-c", "cmake -S native-tests -B build/native-tests >/dev/null && cmake --build build/native-tests --parallel >/dev/null"]
CORE_TESTS = ["build/native-tests/leanmark_core_tests"]


def core_failures():
    """Builds and runs the core tests; their failed checks, or why the build failed."""
    build = subprocess.run(CORE_BUILD, cwd=ROOT, capture_output=True, text=True)
    if build.returncode != 0:
        lines = (build.stderr or build.stdout).strip().splitlines()
        return ["(build failed: " + (lines[-1][:120] if lines else "") + ")"]
    run = subprocess.run(CORE_TESTS, cwd=ROOT, capture_output=True, text=True)
    failed = [f"CoreTests: {line[6:]}" for line in (run.stdout + run.stderr).splitlines() if line.startswith("FAIL: ")]
    if not failed and run.returncode != 0:
        failed = [f"(core tests exited with {run.returncode})"]
    return failed


def script_failures(script):
    """Runs a shell test; its failed checks, or its exit status."""
    run = subprocess.run(["bash", script], cwd=ROOT, capture_output=True, text=True)
    name = pathlib.Path(script).name
    failed = [f"{name}: {line[6:]}" for line in (run.stdout + run.stderr).splitlines() if line.startswith("FAIL: ")]
    if not failed and run.returncode != 0:
        failed = [f"({name} exited with {run.returncode})"]
    return failed


def failures(results):
    found = []
    for path in sorted((ROOT / results).rglob("TEST-*.xml")):
        # A failure message can hold control characters that XML does not
        # allow, such as the bytes of a damaged file in PlacesTest.
        text = re.sub(r"&#(x[0-9a-fA-F]+|[0-9]+);", "?", path.read_text(encoding="utf-8", errors="replace"))
        suite = ElementTree.fromstring(re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f\ufffe\uffff]", "?", text))
        for case in suite.iter("testcase"):
            if case.find("failure") is not None or case.find("error") is not None:
                found.append(f"{(case.get('classname') or suite.get('name')).split('.')[-1]}.{case.get('name')}")
    return found


def main():
    entries = json.loads((ROOT / sys.argv[1]).read_text())
    wanted = sys.argv[2]
    print("| Mutation | File | First failing test | Failing tests |")
    print("| --- | --- | --- | ---: |")
    for entry in entries:
        if entry["suite"] != wanted:
            continue
        path = ROOT / entry["file"]
        original = path.read_text()
        if original.count(entry["old"]) != 1:
            print(f"| {entry['name']} | {entry['file']} | pattern not found once | - |", flush=True)
            continue
        if wanted in ("core", "script"):
            path.write_text(original.replace(entry["old"], entry["new"]))
            try:
                failed = core_failures() if wanted == "core" else script_failures(entry["script"])
            finally:
                path.write_text(original)
            first = failed[0] if failed else "NOT CAUGHT"
            print(f"| {entry['name']} | `{entry['file'].split('/')[-1]}` | {first} | {len(failed)} |", flush=True)
            continue
        command, results = SUITES[wanted]
        classes = [f"{PACKAGE}.{name}" for name in entry.get("tests", [])]
        if classes and wanted == "device":
            command = command + ["-Pandroid.testInstrumentationRunnerArguments.class=" + ",".join(classes)]
        elif classes:
            command = command + [part for name in classes for part in ("--tests", name)]
        subprocess.run(["rm", "-rf", str(ROOT / results)])
        path.write_text(original.replace(entry["old"], entry["new"]))
        try:
            run = subprocess.run(command, cwd=ROOT, capture_output=True, text=True)
            failed = failures(results)
            if not failed and run.returncode != 0:
                failed = ["(build failed: " + run.stderr.strip().splitlines()[-1][:120] + ")"] if run.stderr.strip() else ["(build failed)"]
        finally:
            path.write_text(original)
        first = failed[0] if failed else "NOT CAUGHT"
        print(f"| {entry['name']} | `{entry['file'].split('/')[-1]}` | {first} | {len(failed)} |", flush=True)


main()
