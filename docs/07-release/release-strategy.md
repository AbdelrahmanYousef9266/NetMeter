# Initial Release Strategy

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-04

## Versioning

- `versionName` follows `MAJOR.MINOR.PATCH`, where `MINOR` is the roadmap version. Examples: V0.1 → `0.1.0`, V0.95 → `0.95.0`, V1.0 → `1.0.0`.
- `versionCode` = `MAJOR × 10000 + MINOR × 100 + PATCH`. Examples: `0.1.0` → 100, `0.95.2` → 9502, `1.0.0` → 10000. It always increases.
- Git tags: `v0.1.0`, `v0.95.0`, `v1.0.0`.

## Branching and integration

- Trunk-based: `main` is always releasable. Changes arrive by pull request from a short-lived branch and are merged only when CI is green. Squash merge.
- NetMeter has one developer, Abdelrahman (sole developer). There is no second reviewer or approver. Before merging, Abdelrahman self-reviews the diff, and the CI checks are the independent gate.

### Merge protection on `main` (recorded 2026-10-04)

- A branch ruleset for `main` exists in GitHub but is **not enforced**. The repository is private on GitHub Free, which does not enforce rulesets or branch protection for private repositories. No plan upgrade is planned.
- Protection therefore relies on process:
  1. Every change goes on a branch and arrives by pull request. Nothing is pushed directly to `main`.
  2. A pull request is merged only when every CI job on it is green (`checks` and the API 36 instrumented job). A red or still-running pull request is not merged.
  3. A local Git `pre-push` hook on the development machine blocks direct pushes to `main`. Git hooks are not versioned, so the hook exists only on that machine and must be re-created on any new clone.
- Residual risk: an accidental merge of a red pull request is still possible, because GitHub does not block it (RISK-019). If one happens, the fix is a revert pull request to `main`, CI green on the revert, and a note in the test plan's execution log. A release tag is created only on a commit whose CI run on `main` is green.
- A version is complete when it meets the [Definition of Done](definition-of-done.md) and its tag is created on `main`.
- `CHANGELOG.md` is created with V0.1 and updated in each version.

## Distribution by phase

| Phase | Versions | Channel | Notes |
|---|---|---|---|
| Development | V0.1 – V0.2 | Local builds and CI artifacts installed on the developer's own devices | No public distribution. |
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
