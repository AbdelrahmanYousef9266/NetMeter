# Initial Release Strategy

> **Status:** Draft · **Owner:** Project owner · **Last updated:** 2026-10-04

## Versioning

- `versionName` follows `MAJOR.MINOR.PATCH`, where `MINOR` is the roadmap version. Examples: V0.1 → `0.1.0`, V0.95 → `0.95.0`, V1.0 → `1.0.0`.
- `versionCode` = `MAJOR × 10000 + MINOR × 100 + PATCH`. Examples: `0.1.0` → 100, `0.95.2` → 9502, `1.0.0` → 10000. It always increases.
- Git tags: `v0.1.0`, `v0.95.0`, `v1.0.0`.

## Branching and integration

- Trunk-based: `main` is always releasable and protected. Changes arrive by pull request with CI green and review approved.
- Short-lived feature branches. Squash merge.
- A version is complete when it meets the [Definition of Done](definition-of-done.md) and its tag is created on `main`.
- `CHANGELOG.md` is created with V0.1 and updated in each version.

## Distribution by phase

| Phase | Versions | Channel | Notes |
|---|---|---|---|
| Development | V0.1 – V0.2 | Local builds and CI artifacts installed on the team's own devices | No public distribution. |
| Play internal testing | From V0.3 (recommended) | Google Play internal testing track | Needs OD-006 decided. Uploading fixes the application ID (ADR-0011) permanently. Surfaces Play policy issues early, before the restricted permissions of V0.5. |
| Closed testing | V0.95 | Google Play closed testing track | For personal developer accounts created after November 2023, Play currently requires at least 12 testers opted in for 14 continuous days before production access (RISK-009, OD-006). |
| Production | V1.0 | Google Play production, staged rollout | See below. |

## Production rollout (V1.0)

| Stage | Users | Minimum duration | Advance when |
|---|---|---|---|
| 1 | 10% | 2 days | No P0/P1 reports; Play vitals crash and ANR rates below Play's bad-behaviour thresholds |
| 2 | 25% | 2 days | Same |
| 3 | 50% | 2 days | Same |
| 4 | 100% | — | — |

**Halt** the rollout on any P0 defect, any privacy defect, or vitals above threshold. A fixed build is released as a new version code. There is no in-app telemetry. Monitoring uses Play Console vitals, pre-launch reports, and user reports only.

## Signing

- Google Play App Signing manages the app signing key.
- The upload key is kept outside the repository with an offline backup. Custody is OD-016.
- CI does not sign release builds until a decision on CI secret handling is recorded in an ADR.

## Bug severity

| Severity | Definition | Release impact |
|---|---|---|
| P0 | Crash on launch, data loss, security vulnerability, data leaving the device, or an unexpected permission. | Blocks release. Halts rollout. |
| P1 | A core feature is broken, a finding is overstated (classification above its evidence), privacy text is inaccurate, or an accessibility blocker exists. | Blocks release. |
| P2 | A feature is degraded with a workaround, or a visual defect affects usability. | Fix scheduled. Does not block. |
| P3 | Cosmetic issue or minor improvement. | Backlog. |

## Release checklist (each tagged version)

- [ ] Definition of Done met.
- [ ] Release build from the tagged commit, built by CI.
- [ ] Merged manifest and dependency report archived with the release.
- [ ] Privacy statements and the Data Safety draft re-checked (PRIV-CTRL-008).
- [ ] Changelog and release notes written. Release notes follow the language rules.
- [ ] For Play releases: declarations current (`QUERY_ALL_PACKAGES`, VpnService, foreground service types), target API meets the Play requirement (NFR-COMPLY-002).
