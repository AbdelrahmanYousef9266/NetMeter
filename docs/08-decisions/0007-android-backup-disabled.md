# ADR-0007: Android Backup Disabled

- **Status:** Accepted
- **Date:** 2026-10-04
- **Deciders:** Project owner, Privacy & security reviewer
- **Related:** NFR-PRIVACY-004, PRIV-CTRL-003, TM-001, TC-V01-011

## Context

Android Auto Backup uploads app data to the user's cloud backup by default. Device-to-device transfer copies it to a new phone. NetMeter will store DC-3 and DC-4 data (usage history, app inventory, findings, destinations). Uploading it would contradict NFR-PRIVACY-001. For apps targeting API 31+, `allowBackup="false"` alone does not stop device-to-device transfer.

## Decision

From V0.1:

- `android:allowBackup="false"`.
- `android:dataExtractionRules` pointing to rules that exclude all domains from both `cloud-backup` and `device-transfer` (Android 12+).
- `android:fullBackupContent` pointing to rules that exclude all domains (Android 10–11).

## Alternatives considered

| Option | Why not chosen |
|---|---|
| Allow backup of settings only | Settings are low value. Simpler to exclude everything and avoid mistakes as data types are added. |
| Allow device transfer only | Still copies DC-3/DC-4 data off the device. May be reconsidered as an opt-in later. |

## Consequences

- **Positive:** No app data reaches cloud backups or new devices.
- **Negative / costs:** Users lose history and settings when they change phones or reinstall. User-initiated export (FR-TRAFFIC-008) is the supported way to keep history.

## Revisit when

Users request migration. Any change must keep DC-3/DC-4 data out of cloud backup unless it passes the external transmission gate.
