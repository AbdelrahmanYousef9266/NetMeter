"""V0.95 step 11 (TC-V095-017): counts in a copy of NetMeter's database, and the comparison of two such counts.

Reads local files only (V0.95 Test Plan section 11.1, Parts 1, 3, and 8); no network access, nothing installed,
standard library only. The database files given are never opened: they are copied to a temporary folder first, the
copy is opened (SQLite may replay its -wal there), and the copy is deleted. Prints table names and counts only: never
an app key, a finding id, a day, or a byte value.

    python -I scripts/db_counts.py count <folder with netmeter.db, -wal, -shm>      prints key=value lines
    python -I scripts/db_counts.py compare <counts file A> <counts file B>          prints each key: same or differs

Keys: schema (SQLite user_version), integrity (PRAGMA integrity_check), history.days (distinct days of the device
history), the row count of every table, marks by status, and testApk.anchor (the one baseline anchor of NetLucid's own
test package, `com.teckflame.netlucid.test` since V0.95.1, the V0.9 step 7 note).

Exit code 0: counted (count), or every key the same (compare); 1: compare found a difference, or the integrity check
failed; 2: a file is missing or not a NetMeter database.
"""

import shutil
import sqlite3
import sys
import tempfile
from pathlib import Path

TABLES = ["app_daily_usage", "device_daily_usage", "finding_acknowledgement", "baseline_anchor", "seen_finding"]
TEST_APK_KEY = "pkg:com.teckflame.netlucid.test"  # V0.95.1 (ADR-0021); 0.95.0 and earlier: netmeter.test


def count(folder):
    src = Path(folder)
    if not (src / "netmeter.db").is_file():
        print(f"Input problem: {src / 'netmeter.db'} not found")
        return 2
    tmp = Path(tempfile.mkdtemp())
    try:
        for file in src.glob("netmeter.db*"):
            shutil.copy(file, tmp / file.name)
        db = sqlite3.connect(tmp / "netmeter.db")
        try:
            present = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type = 'table'")}
            missing = [table for table in TABLES if table not in present]
            if missing:
                print(f"Input problem: not a NetMeter schema 4 database (missing tables: {', '.join(missing)})")
                return 2
            integrity = db.execute("PRAGMA integrity_check").fetchone()[0]
            lines = [
                f"schema={db.execute('PRAGMA user_version').fetchone()[0]}",
                f"integrity={integrity}",
                f"history.days={db.execute('SELECT COUNT(DISTINCT day) FROM device_daily_usage').fetchone()[0]}",
            ]
            lines += [f"rows.{table}={db.execute(f'SELECT COUNT(*) FROM {table}').fetchone()[0]}" for table in TABLES]
            for status, n in db.execute(
                "SELECT status, COUNT(*) FROM finding_acknowledgement GROUP BY status ORDER BY status"
            ):
                lines.append(f"marks.{status}={n}")
            test_apk = db.execute("SELECT COUNT(*) FROM baseline_anchor WHERE app_key = ?", (TEST_APK_KEY,)).fetchone()[0]
            lines.append(f"testApk.anchor={test_apk}")
        finally:
            db.close()
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
    print("\n".join(lines))
    return 0 if integrity == "ok" else 1


def decode(data):
    """Text from bytes: UTF-16 when it has a BOM (PowerShell 5.1's Tee-Object and Out-File write UTF-16 LE), else UTF-8."""
    if data.startswith((b"\xff\xfe", b"\xfe\xff")):
        return data.decode("utf-16", errors="replace")
    return data.decode("utf-8-sig", errors="replace")


def read_counts(path):
    file = Path(path)
    if not file.is_file():
        raise FileNotFoundError(path)
    pairs = {}
    for line in decode(file.read_bytes()).splitlines():
        line = line.strip().lstrip("﻿")
        if "=" in line:
            key, value = line.split("=", 1)
            pairs[key.strip()] = value.strip()
    return pairs


def compare(path_a, path_b):
    try:
        a, b = read_counts(path_a), read_counts(path_b)
    except FileNotFoundError as error:
        print(f"Input problem: {error} not found")
        return 2
    if not a or not b:
        print("Input problem: a counts file is empty")
        return 2
    differs = 0
    for key in list(a) + [key for key in b if key not in a]:
        same = a.get(key) == b.get(key)
        differs += not same
        print(f"{key}: {a.get(key, '(absent)')} -> {b.get(key, '(absent)')}  {'same' if same else 'DIFFERS'}")
    print("All the same." if not differs else f"{differs} key(s) differ: explain each (Part 8) or STOP.")
    return 0 if not differs else 1


def main(argv):
    if len(argv) == 3 and argv[1] == "count":
        return count(argv[2])
    if len(argv) == 4 and argv[1] == "compare":
        return compare(argv[2], argv[3])
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
