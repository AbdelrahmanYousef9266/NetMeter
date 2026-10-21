"""V0.95 step 11 (TC-V095-013): the release log check by tag, from a saved `logcat -v tag` file.

Reads two local text files (V0.95 Test Plan section 11.1, Part 7); no network access, nothing installed, standard
library only. Prints counts and log tags only: never a package name, an address, or a log message.

    python -I scripts/release_log_check.py <logcat file> <packages file> --build benchmark
    python -I scripts/release_log_check.py <logcat file> <packages file> --build debug

    <logcat file>    `adb logcat -d -v tag --uid=<uid>`: one line per entry, "P/Tag: message"
    <packages file>  `adb shell pm list packages --user 0`: one "package:<name>" per line (the names to look for)

Each log line is either **NetMeter's own** (its tag is `NetMeterHistory`, the only tag NetMeter's code uses, in debug
builds only, or any tag containing "netmeter", "netlucid", or "teckflame", so a tag added later is caught too;
Android's runtime also logs under the process name cut to its last 15 characters, `kflame.netmeter` (0.95.0) or
`kflame.netlucid` (0.95.1, ADR-0021), which is not NetMeter's code but counts as own: the safe side, V0.95 step 11)
or a **framework**
line (Android, the phone maker's framework, or a library, written inside NetMeter's process). Counted in both:
installed package names (NetMeter's own application IDs excluded; names without a dot, such as the system package
"android", are words, not identifiers, and are not counted), IPv4-looking strings, MAC- or IPv6-looking strings.

Pass: NetMeter's own lines contain 0 package names, 0 IPv4, 0 MAC/IPv6 strings. Framework lines are counted and their
tags listed; they are not a failure (V0.9 step 11 Part 7). With --build benchmark (or release), any own line at all is
also reported as a failure: the release source set has no log call (TC-V04-020), and R8 removes Log.v, .d, and .i.

Exit code 0: pass; 1: an own line holds an identifier (or, on a release-like build, an own line exists); 2: a file is
missing or empty.
"""

import argparse
import re
import sys
from collections import Counter
from pathlib import Path

# V0.95.1 (ADR-0021): the netlucid IDs; the old netmeter IDs stay excluded while the old app may still be installed.
OWN_IDS = {
    "com.teckflame.netlucid", "com.teckflame.netlucid.benchmark", "com.teckflame.netlucid.test",
    "com.teckflame.netmeter", "com.teckflame.netmeter.benchmark", "com.teckflame.netmeter.test",
}
OWN_TAG = "NetMeterHistory"
OWN_TAG_PATTERN = re.compile(r"netmeter|netlucid|teckflame", re.IGNORECASE)
LINE = re.compile(r"^([VDIWEFAS])/(.*?): ?(.*)$")
SEPARATOR = re.compile(r"^-+ beginning of ")
DOTTED = re.compile(r"[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+")
IPV4 = re.compile(r"(?<![\d.])(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})(?![\d.])")
MAC_OR_IPV6 = re.compile(r"(?i)(?<![0-9a-f:])([0-9a-f]{1,4}:){5,7}[0-9a-f]{1,4}(?![0-9a-f:])")


class InputError(Exception):
    pass


def read_lines(path):
    file = Path(path)
    if not file.is_file():
        raise InputError(f"{path}: not found")
    data = file.read_bytes()
    # UTF-16 when it has a BOM (a file written by PowerShell 5.1's Tee-Object or Out-File), else UTF-8.
    text = data.decode("utf-16" if data.startswith((b"\xff\xfe", b"\xfe\xff")) else "utf-8-sig", errors="replace")
    lines = [line.rstrip("\r\n") for line in text.splitlines()]
    if not any(line.strip() for line in lines):
        raise InputError(f"{path}: empty")
    return lines


def package_names(lines):
    names = set()
    for line in lines:
        line = line.strip().lstrip("﻿")
        if line.startswith("package:"):
            name = line[len("package:"):].strip()
            if "." in name and name not in OWN_IDS:
                names.add(name)
    if not names:
        raise InputError("the packages file lists no package (expected `pm list packages --user 0` output)")
    return names


def names_in(text, names):
    """Package names in the text: a dotted word, or its start up to a dot (`a.b.c.Activity` contains `a.b.c`)."""
    found = set()
    for token in DOTTED.findall(text):
        parts = token.split(".")
        for end in range(2, len(parts) + 1):
            candidate = ".".join(parts[:end])
            if candidate in names:
                found.add(candidate)
    return found


def ipv4_count(text):
    return sum(1 for m in IPV4.finditer(text) if all(int(octet) <= 255 for octet in m.groups()))


class Bucket:
    def __init__(self):
        self.lines = 0
        self.names = set()
        self.name_lines = 0
        self.ipv4 = 0
        self.mac_or_ipv6 = 0
        self.tags = Counter()

    def add(self, tag, text, names):
        self.lines += 1
        self.tags[tag] += 1
        found = names_in(text, names)
        if found:
            self.name_lines += 1
            self.names |= found
        self.ipv4 += ipv4_count(text)
        self.mac_or_ipv6 += len(MAC_OR_IPV6.findall(text))

    def summary(self):
        return (f"lines={self.lines} package-name lines={self.name_lines} (distinct names {len(self.names)}) "
                f"ipv4={self.ipv4} mac/ipv6={self.mac_or_ipv6}")


def printable_tags(tags, names):
    shown = []
    withheld = 0
    for tag, count in sorted(tags.items(), key=lambda item: (-item[1], item[0])):
        if names_in(tag, names) or ipv4_count(tag) or MAC_OR_IPV6.search(tag):
            withheld += 1
        else:
            shown.append(f"{tag or '(empty tag)'} ({count})")
    if withheld:
        shown.append(f"[{withheld} tag(s) withheld: the tag itself contains an identifier]")
    return shown


def main(argv):
    parser = argparse.ArgumentParser(description="NetMeter release log check by tag (TC-V095-013)")
    parser.add_argument("logcat")
    parser.add_argument("packages")
    parser.add_argument("--build", choices=["benchmark", "release", "debug"], required=True)
    args = parser.parse_args(argv[1:])
    try:
        log = read_lines(args.logcat)
        names = package_names(read_lines(args.packages))
    except InputError as error:
        print(f"Input problem: {error}")
        return 2

    own, framework, untagged = Bucket(), Bucket(), Bucket()
    separators = 0
    for line in log:
        if not line.strip():
            continue
        if SEPARATOR.match(line):
            separators += 1
            continue
        match = LINE.match(line)
        if match is None:
            untagged.add("(no tag)", line, names)
            continue
        tag = match.group(2).strip()
        bucket = own if tag == OWN_TAG or OWN_TAG_PATTERN.search(tag) else framework
        bucket.add(tag, line, names)

    print(f"Installed package names looked for: {len(names)} (NetMeter's own IDs excluded)")
    print(f"Log lines: own {own.lines}, framework {framework.lines}, without a tag {untagged.lines}; "
          f"buffer separators {separators}")
    print(f"NetMeter's own lines (tag {OWN_TAG}, or a tag with 'netmeter', 'netlucid', or 'teckflame'): "
          f"{own.summary()}")
    if own.lines:
        print("  own tags: " + ", ".join(printable_tags(own.tags, names)))
    print(f"Framework lines (counted, not a failure): {framework.summary()}")
    for tag in printable_tags(framework.tags, names):
        print(f"  {tag}")
    if untagged.lines:
        print(f"Lines without a tag (counted with the framework lines, not a failure): {untagged.summary()}")

    failures = []
    if own.names or own.ipv4 or own.mac_or_ipv6:
        failures.append("NetMeter's own lines contain an identifier")
    if args.build in ("benchmark", "release") and own.lines:
        failures.append("a release-like build wrote lines under NetMeter's own tags (its code has no log call)")
    if args.build == "debug" and not own.lines:
        print("Note: no NetMeterHistory line (the history copy wasn't logged in this capture); not a failure.")
    if failures:
        for failure in failures:
            print(f"FAIL: {failure}")
        return 1
    print("PASS: NetMeter's own lines contain 0 package names, 0 IPv4, 0 MAC/IPv6 strings.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
