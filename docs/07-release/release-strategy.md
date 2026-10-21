# Initial Release Strategy

> **Status:** Draft · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-14
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## Versioning

- `versionName` follows `MAJOR.MINOR.PATCH`, where `MINOR` is the roadmap version. Examples: V0.1 → `0.1.0`, V0.95 → `0.95.0`, V1.0 → `1.0.0`.
- `versionCode` = `MAJOR × 10000 + MINOR × 100 + PATCH`. Examples: `0.1.0` → 100, `0.95.2` → 9502, `1.0.0` → 10000. It always increases.
- Git tags: `v0.1.0`, `v0.95.0`, `v1.0.0`.

## Branching and integration

- Trunk-based: `main` is always releasable. Changes arrive by pull request from a short-lived branch and are merged only when CI is green. Squash merge.
- NetLucid has one developer, Abdelrahman (sole developer). There is no second reviewer or approver. Before merging, Abdelrahman self-reviews the diff, and the CI checks are the independent gate.

### Merge protection on `main` (recorded 2026-10-04)

- *Updated 2026-10-14:* **required status checks are enforced on `main`**: "Checks (build, lint, detekt, unit tests, verification)" and "Instrumented tests (API 36)" (*2026-10-20:* and "Instrumented tests (API 37)" from 0.95.0, added by the owner at V0.95 step 12). A pull request can't be merged until "Checks (build, lint, detekt, unit tests, verification)", "Instrumented tests (API 36)", and "Instrumented tests (API 37)" all report green (the V0.7 merge was held by a stale required check name, step 15; lesson in the release procedure below). *(Recorded 2026-10-04: a ruleset existed but was not enforced on the private repository on GitHub Free.)*
- Protection therefore relies on process:
  1. Every change goes on a branch and arrives by pull request. Nothing is pushed directly to `main`.
  2. A pull request is merged only when every CI job on it is green (`checks` and the API 36 instrumented job). A red or still-running pull request is not merged.
  3. A local Git `pre-push` hook on the development machine blocks direct pushes to `main`. Git hooks are not versioned, so the hook exists only on that machine and must be re-created on any new clone.
- Residual risk: an accidental merge of a red pull request was possible while nothing was enforced (RISK-019); since the required checks (2026-10-14) GitHub blocks it for those two jobs, while the weekly and manual API 29/33 runs are not required. If one happens, the fix is a revert pull request to `main`, CI green on the revert, and a note in the test plan's execution log. A release tag is created only on a commit whose CI run on `main` is green.
- A version is complete when it meets the [Definition of Done](definition-of-done.md) and its tag is created on `main`.
- `CHANGELOG.md` is created with V0.1 and updated in each version.

### Release procedure (from V0.6, OD-062, 2026-10-11)

Each version is released in this order. The exact commands are in the version plan (V0.6: [V0.6 Plan §13.1](v0.6-plan.md#131-release-step-11-commands-od-062)).

1. **Code pull request** (`plan/vX.Y` → `main`): every CI job green, plus a manual run on API 29 and 33; **Squash and merge**; the push-to-`main` CI run green. *Lesson (V0.7, 2026-10-13): `main`'s required status checks still named the job "build, lint, detekt, unit tests, verification", its name before V0.5 (now "Checks (build, lint, detekt, unit tests, verification)"), so the required check could never report and pull request #33 couldn't be merged without a bypass. The required check was renamed before the merge; no bypass was used.* **When a CI job is renamed, update the required status checks in the same pull request.** *Lesson (V0.6 and V0.7): `cc9d7f5` "V0.6: Network security (passive) — in progress (#26)" and `52cdd8a` "plan: start V0.7 (detection engine and alert center) (#33)" kept the title GitHub pre-filled, from the pull request or its first commit, instead of the planned "VX.Y: <Title> (#nn)"; `main`'s history is not rewritten.* **Always edit the squash commit title before confirming the merge: GitHub pre-fills it from the first commit.**
2. **Docs-final branch, always from freshly pulled `main`:** `git switch main`, `git pull --ff-only`, `git log -1` shows the code squash merge, then `git switch -c docs/vX.Y-final`; `git log origin/main..HEAD` is empty before the first edit. *Lesson (V0.5): `docs/v0.5-final` was first created from `plan/v0.5`, and pull request #25 had conflicts.* The pull request title is `docs: VX.Y final results, readiness verdict, changelog X.Y.0`; squash-merged after green CI.
3. **Tag only with the tagging guard**, from the repository root, first with `-DryRun`, then without:

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\release\tag-release.ps1 -Version x.y.z -Title "<title>" [-DryRun]
   ```

   The script is pure ASCII (no BOM needed): Windows PowerShell 5.1 reads a BOM-less script in the system code page, so any non-ASCII character would be misread; keep it ASCII when editing. It refuses unless: current branch `main`; clean working tree (untracked files count, ignored do not); local `main` equals `main` on `origin` (`git ls-remote`; a real run fetches first); `HEAD`'s subject starts with `docs: V<major.minor> final` and ends with `(#nn)` (the docs-final squash merge); `versionName` in `app/build.gradle.kts` at `HEAD` equals `-Version`; `versionCode` equals MAJOR × 10000 + MINOR × 100 + PATCH; `CHANGELOG.md` has `## [<Version>]`; tag `v<Version>` exists neither locally nor on `origin`. It creates the annotated tag, pushes it, and verifies that the peeled tag on `origin` equals `HEAD` (PASS). *Lesson: `v0.4.0` and `v0.5.0` were both first tagged on the code merge and then moved.* Never tag by hand.
4. **GitHub pre-release** from the tag, with **no attachments**: no APK (the release build is unsigned until the upload key exists, OD-016) and no CI reports; the merged-manifest and dependency evidence lives in the version's release readiness file and test plan, as decided in V0.9. *(Corrected 2026-10-20, V0.95 step 12: this step first said "with the merged release manifest and the dependency report attached"; `v0.7.0` and `v0.9.0` were published with none.)*

## Distribution by phase

| Phase | Versions | Channel | Notes |
|---|---|---|---|
| Development | V0.1 – V0.2 | Local builds and CI artifacts installed on the developer's own devices | No public distribution. |
| Play internal testing | V0.95, after OD-006 (planned from V0.3 but never started: no Play account yet; [V0.95 Plan](v0.95-plan.md) §13.3) | Google Play internal testing track | Needs OD-006 decided. Uploading fixes the application ID (ADR-0011) permanently. Surfaces Play policy issues early, before the restricted permissions of V0.5. |
| Closed testing | V0.95 | Google Play closed testing track | For personal developer accounts created after November 2023, Play currently requires at least 12 testers opted in for 14 continuous days before production access (RISK-009, OD-006). *V0.95 (2026-10-16, OD-108):* conditional on OD-006: for an organization account, an internal or closed test on the owner's devices and an emulator with Google Play. |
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
- [ ] Tag created with the tagging guard (`scripts/release/tag-release.ps1`, PASS) on the docs-final merge commit of `main`; docs-final branch created from freshly pulled `main` (Release procedure above).
- [ ] Release build from the tagged commit, built by CI.
- [ ] Merged manifest and dependency report archived with the release.
- [ ] Privacy statements and the Data Safety draft re-checked (PRIV-CTRL-008).
- [ ] Changelog and release notes written. Release notes follow the language rules.
- [ ] For Play releases: declarations current (`QUERY_ALL_PACKAGES`, VpnService, foreground service types), target API meets the Play requirement (NFR-COMPLY-002).
