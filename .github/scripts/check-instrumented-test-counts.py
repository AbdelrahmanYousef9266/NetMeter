#!/usr/bin/env python3
"""Fails when a module that has instrumented tests reported none (V0.95, owner decision 2026-10-17).

On the first API 37 run (2026-10-17) the framework restarted during the test runs: six modules' runs were reported as
SKIPPED with 0 tests and two more returned 0 tests, and none of them made the Gradle command fail, so the job could
have been green with whole modules untested. This check runs after the instrumented tests on every API level.

A module "has instrumented tests" when a file under its src/androidTest contains "@Test". Its executed count is the
sum of the "tests" attributes in its TEST-*.xml under build/outputs/androidTest-results/connected/. That count
includes tests skipped by an assumption (phone-only checks, emulator-only tests without their argument), which the
results write as <failure> while the run itself passes: a skipped test counts as executed, so those checks never trip
this one. Only the count is checked here; pass or fail comes from the Gradle commands' exit codes, as before.

Usage: python3 .github/scripts/check-instrumented-test-counts.py [results root]
  The results root defaults to the repository root (the CI layout); a downloaded artifact folder can be given instead.
Exit codes: 0 = every module with instrumented tests reported at least one; 1 = at least one reported none.
"""
import pathlib
import sys
import xml.etree.ElementTree as ET

REPO = pathlib.Path(__file__).resolve().parents[2]
SKIPPED_DIRS = {"build", "build-logic", ".gradle", ".git", ".github", "Claude outputs"}


def modules_with_instrumented_tests():
    found = []
    for android_test in REPO.rglob("src/androidTest"):
        relative = android_test.relative_to(REPO)
        if any(part in SKIPPED_DIRS for part in relative.parts):
            continue
        sources = [p for p in android_test.rglob("*") if p.suffix in (".kt", ".java") and p.is_file()]
        if any("@Test" in p.read_text(encoding="utf-8", errors="replace") for p in sources):
            found.append(relative.parent.parent.as_posix())
    return sorted(found)


def executed_tests(results_root, module):
    total = 0
    reports = sorted((results_root / module / "build/outputs/androidTest-results/connected").rglob("TEST-*.xml"))
    for report in reports:
        root = ET.parse(report).getroot()
        suites = [root] if root.tag == "testsuite" else list(root.iter("testsuite"))
        if suites:
            total += sum(int(suite.get("tests", "0")) for suite in suites)
        else:
            total += int(root.get("tests", "0"))
    return total, len(reports)


def main():
    results_root = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else REPO
    modules = modules_with_instrumented_tests()
    empty = []
    print(f"Instrumented test counts ({len(modules)} modules with androidTest tests; results in {results_root}):")
    for module in modules:
        count, reports = executed_tests(results_root, module)
        state = "ok" if count > 0 else "NO TESTS"
        print(f"  {module}: {count} test(s) in {reports} report(s) - {state}")
        if count == 0:
            empty.append(module)
    if empty:
        print(f"::error title=Module reported no instrumented tests::{', '.join(empty)} reported 0 executed tests "
              "(a skipped or interrupted run). Read the module's results and the emulator log.")
        return 1
    print("Every module with instrumented tests reported at least one executed test.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
