"""V0.95 step 6 (TC-V095-006, -007, -008): summarizes the S22 performance pass from the files the procedure writes.

Reads only the text files in one folder (V0.95 Test Plan section 6.1); no network access, nothing installed, standard
library only. Prints counts, milliseconds, and percentages (no names), and the verdict against the OD-010 targets.

    python -I scripts/perf_summary.py "Claude outputs/perf/v095-step6"

Files read from that folder:
    start-benchmark.txt, start-debug.txt   the `am start -W` lines ("TotalTime: 312"), five each
    frames-<screen>.txt                    the two gfxinfo lines ("Total frames rendered: …", "Janky frames: …")
    scan-sections.txt                      the Perfetto query result: section name and milliseconds, in time order

Exit code 0: every value is present and every target is met; 1: a target is missed; 2: a file is missing or wrong.
A missed target is reported, never adjusted: the targets are OD-010's (owner decision).
"""

import re
import statistics
import sys
from pathlib import Path

COLD_START_TARGET_MS = 1500.0  # NFR-PERF-001
JANKY_TARGET_PERCENT = 5.0  # NFR-PERF-002 (under)
SCAN_TARGET_MS = 1000.0  # NFR-PERF-007
START_RUNS = 5
SCANS = 10
PRIMARY_SCREENS = ["dashboard", "appsecurity", "privacy", "alerts", "appusage", "history"]
OPTIONAL_SCREENS = ["network", "networksecurity", "settings"]
SCAN = "NetMeter scan"
LAPS = [
    "inventory", "rules", "history read", "correlation", "baseline", "report", "seen", "marks read",
    "installed ids", "apply marks", "remove marks", "assemble",
]


class InputError(Exception):
    pass


def median(values):
    """The middle value of an odd count; the mean of the two middle values of an even count."""
    return statistics.median(values)


def read(folder, name):
    path = folder / name
    if not path.is_file():
        raise InputError(f"{name}: missing")
    return path.read_text(encoding="utf-8-sig", errors="replace")


def cold_starts(folder, name):
    values = [float(v) for v in re.findall(r"TotalTime:\s*(\d+)", read(folder, name))]
    if len(values) != START_RUNS:
        raise InputError(f"{name}: {len(values)} TotalTime values, expected {START_RUNS}")
    return values


def frames(folder, screen):
    text = read(folder, f"frames-{screen}.txt")
    if re.search(r"does not scroll", text, re.IGNORECASE):
        return None
    total = re.search(r"Total frames rendered:\s*(\d+)", text)
    janky = re.search(r"^\s*Janky frames:\s*(\d+)", text, re.MULTILINE)
    if not total or not janky:
        raise InputError(f"frames-{screen}.txt: no 'Total frames rendered' or 'Janky frames' line")
    rendered, slow = int(total.group(1)), int(janky.group(1))
    if rendered == 0:
        raise InputError(f"frames-{screen}.txt: 0 frames rendered (the scroll didn't run?)")
    return rendered, slow, 100.0 * slow / rendered


def scans(folder):
    """Groups the section rows into scans: each "NetMeter scan" row starts one, its laps follow in time order."""
    groups = []
    for line in read(folder, "scan-sections.txt").splitlines():
        match = re.match(r"\s*(NetMeter scan(?::\s*([a-z ]+?))?)\s*[\t,;|]?\s*(-?\d+(?:\.\d+)?)\s*$", line)
        if not match:
            continue
        lap, ms = match.group(2), float(match.group(3))
        if ms < 0:
            raise InputError("scan-sections.txt: a section that never ended (a duration below 0)")
        if lap is None:
            groups.append({"total": ms, "laps": {}})
        elif not groups:
            raise InputError(f"scan-sections.txt: lap '{lap}' before the first '{SCAN}' row")
        elif lap not in LAPS:
            raise InputError(f"scan-sections.txt: unknown lap '{lap}'")
        else:
            groups[-1]["laps"][lap] = groups[-1]["laps"].get(lap, 0.0) + ms
    if len(groups) != SCANS:
        raise InputError(f"scan-sections.txt: {len(groups)} '{SCAN}' sections, expected {SCANS}")
    for number, group in enumerate(groups, start=1):
        missing = [lap for lap in LAPS if lap not in group["laps"]]
        if missing:
            raise InputError(f"scan-sections.txt: scan {number} has no lap {', '.join(missing)}")
    return groups


def main(argv):
    if len(argv) != 2:
        print(__doc__)
        return 2
    folder = Path(argv[1])
    missed = []
    try:
        print("TC-V095-006 cold start (am start -W TotalTime, ms)")
        bench = cold_starts(folder, "start-benchmark.txt")
        debug = cold_starts(folder, "start-debug.txt")
        print(f"  benchmark: {bench}  median {median(bench):.0f}  (target <= {COLD_START_TARGET_MS:.0f})")
        print(f"  debug, for comparison only (V0.9: 652): {debug}  median {median(debug):.0f}")
        if median(bench) > COLD_START_TARGET_MS:
            missed.append("NFR-PERF-001 cold start")

        print("TC-V095-007 janky frames (each screen scrolled down and back)")
        for screen in PRIMARY_SCREENS + OPTIONAL_SCREENS:
            optional = screen in OPTIONAL_SCREENS
            if optional and not (folder / f"frames-{screen}.txt").is_file():
                print(f"  {screen}: not run (optional)")
                continue
            result = frames(folder, screen)
            if result is None:
                if not optional:
                    raise InputError(f"frames-{screen}.txt: 'does not scroll' on a primary screen")
                print(f"  {screen}: does not scroll (optional)")
                continue
            rendered, slow, percent = result
            ok = percent < JANKY_TARGET_PERCENT
            print(f"  {screen}: {slow} of {rendered} frames janky, {percent:.2f} %  {'pass' if ok else 'MISSED'}")
            if not ok:
                missed.append(f"NFR-PERF-002 {screen}")

        print("TC-V095-008 scan time (the 'NetMeter scan' section, ms)")
        groups = scans(folder)
        totals = [group["total"] for group in groups]
        print(f"  ten scans: {totals}")
        print(f"  median {median(totals):.1f}  (target <= {SCAN_TARGET_MS:.0f}; V0.9 debug: 647)")
        slowest = max(range(SCANS), key=lambda i: totals[i])
        print(f"  slowest, scan {slowest + 1} ({totals[slowest]:.1f} ms), by lap:")
        for lap in LAPS:
            print(f"    {lap}: {groups[slowest]['laps'][lap]:.1f}")
        if median(totals) > SCAN_TARGET_MS:
            missed.append("NFR-PERF-007 scan time")
    except InputError as error:
        print(f"INPUT ERROR: {error}")
        return 2
    if missed:
        print("MISSED (STOP and report; targets are not changed here, OD-010): " + "; ".join(missed))
        return 1
    print("All targets met.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
