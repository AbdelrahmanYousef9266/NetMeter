# Definition of Done

> **Status:** Baseline · **Owner:** Abdelrahman (sole developer) · **Last updated:** 2026-10-11
>
> *Named NetMeter until 0.95.0 (renamed NetLucid in 0.95.1, OD-013, 2026-10-21).*

## Change level (every pull request)

- [ ] Change traces to a requirement ID, or is explicitly a refactor or chore.
- [ ] Diff self-reviewed before merge. NetLucid has one developer, so there is no second reviewer; CI is the independent check.
- [ ] Android Lint and detekt clean (NFR-MAINT-001).
- [ ] Unit tests added or updated and passing. UI tests for changed screens.
- [ ] CI green, including the manifest, dependency, and module-rule gates.
- [ ] No business logic in composables. ViewModel state exposed as `StateFlow` (NFR-MAINT-004).
- [ ] No new interface, module, or wrapper without a stated purpose (NFR-MAINT-006).
- [ ] User-facing strings in resources and compliant with the [language rules](../05-design/design-principles.md#language-rules).
- [ ] New user-facing Kotlin text must be added to gate 14's file list (`KOTLIN_TEXT_FILES` in build-logic `BannedWordsVerification.kt`; Testing Strategy §5 gate 14).
- [ ] Merged manifest contains no permission and no exported component outside the documented [CI allowlists](../04-security-privacy/security-architecture.md#v01-manifest-allowlists). INTERNET and dangerous, special-access, or sensitive permissions appear only in a version whose ADR introduces them. Any allowlist change states its reason in the pull request and in the Security Architecture.
- [ ] Any new permission or SDK has a register entry ([permissions](../04-security-privacy/permissions-strategy.md), [dependencies](../04-security-privacy/third-party-dependencies.md)) and an ADR.
- [ ] [Privacy impact review checklist](../04-security-privacy/privacy-architecture.md#privacy-impact-review-checklist) completed when the change adds data, a permission, a dependency, or a component.
- [ ] Security review completed when a [trigger](../04-security-privacy/security-architecture.md#security-review-triggers) applies.
- [ ] Docs updated: requirements, traceability matrix, architecture, and data inventory as affected.

## Version level (every roadmap version)

The V0.1 assessment with evidence is in [V0.1 Release Readiness](v0.1-release-readiness.md).

- [ ] All Must requirements for the version are implemented, and each has a passing test or an inspection record in the [RTM](../02-requirements/traceability-matrix.md).
- [ ] Version exit criteria in the [Roadmap](roadmap.md) met.
- [ ] Version test plan executed. No open P0 or P1 defects.
- [ ] Coverage targets met (NFR-MAINT-002).
- [ ] Verified on the minimum (API 29) and target (API 36) levels, plus API 33 (NFR-COMPAT-003).
- [ ] Manifest allowlists re-verified against the real merged release manifest (TC-V01-033 for V0.1, repeated after AndroidX upgrades).
- [ ] Privacy statements (About screen, dashboard banner, Data Safety draft) accurate for this version (PRIV-CTRL-008).
- [ ] Threat model revisited if the version is a review point.
- [ ] Changelog updated.
- [ ] Open decisions needed by the next version are listed with owners.
- [ ] Merged to main and tagged with the version: the docs-final branch created from freshly pulled `main` after the code merge, and the tag created only with the tagging guard (`scripts/release/tag-release.ps1`, PASS) on the docs-final merge commit ([Release procedure](release-strategy.md#release-procedure-from-v06-od-062-2026-10-11)).
