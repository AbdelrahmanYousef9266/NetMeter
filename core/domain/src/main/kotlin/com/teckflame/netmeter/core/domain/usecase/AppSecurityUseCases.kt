package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.CapabilityView
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroupEntry
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SignedFinding
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccessEntry
import com.teckflame.netmeter.core.domain.model.appsecurity.applyMarks
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * One app scan, on demand only (OD-047): the caller runs it while App Security or Privacy Monitor is visible;
 * nothing here schedules work or runs in the background (TC-V03-011).
 *
 * Logic (ADR-0002 amendment):
 * - Android's core components (UID below 10 000) are left out and only counted (2026-10-09); since step 13b the
 *   repository leaves them out before their per-package reads ([InstalledAppsRepository.inventory]).
 * - Each app's install source is classified (OD-053); the rule set runs for every app except NetMeter itself.
 * - Stored marks are applied (OD-046); marks that no longer apply (signer or evidence changed, app removed, rule no
 *   longer triggers) are removed.
 * - A package list that cannot be read gives [DomainError.DataUnavailable].
 */
class ScanAppsUseCase @Inject constructor(
    private val installedApps: InstalledAppsRepository,
    private val marks: FindingMarkRepository,
    private val clock: Clock,
    private val rules: AppFindingRules,
) {
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any read failure is shown; nothing is logged
    suspend operator fun invoke(): DomainResult<AppScan> {
        val inventory = try {
            installedApps.inventory()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            return DomainResult.Failure(DomainError.DataUnavailable)
        }
        val scannedAt = clock.now()
        // Defensive: a repository's inventory never lists core components, but they must never be evaluated.
        val (core, visible) = inventory.apps.partition { it.isCoreComponent }
        val classified = visible.map { app ->
            val source = InstallSourceClassifier.classify(app)
            val findings = if (app.packageName == installedApps.ownPackageName) {
                emptyList()
            } else {
                rules.evaluate(app, source, scannedAt)
            }
            Triple(app, source, findings)
        }
        val signed = classified.flatMap { (app, _, findings) -> findings.map { SignedFinding(it, app.signerDigest) } }
        val stored = marks.marks()
        val marked = applyMarks(signed, stored)
        if (marked.staleMarkIds.isNotEmpty()) marks.remove(marked.staleMarkIds)
        val byId = marked.findings.associateBy { it.id }
        val apps = classified.map { (app, source, findings) ->
            ScannedApp(app, source, findings.map { byId.getValue(it.id) })
        }
        val markedOn = stored.filter { it.findingId !in marked.staleMarkIds }.associate { it.findingId to it.markedOn }
        return DomainResult.Success(AppScan(scannedAt, apps, inventory.coreComponentsLeftOut + core.size, markedOn))
    }
}

/**
 * The Privacy Monitor capability view (FR-PRIVACY-001, OD-048) from a finished [AppScan]: for each special access
 * and each runtime-permission group, the apps allowed it, by package name. A special access is unreadable when no
 * app's state could be read (shown as "Not available on this device"). Being allowed is not using (FR-PRIVACY-002).
 */
class GetCapabilityViewUseCase @Inject constructor() {
    operator fun invoke(scan: AppScan): CapabilityView {
        val apps = scan.apps.sortedBy { it.app.packageName }
        val special = SpecialAccess.entries.map { access ->
            SpecialAccessEntry(
                access = access,
                apps = apps.filter { it.app.isOn(access) },
                readable = apps.isEmpty() || apps.any { it.app.access(access) != AccessState.NOT_AVAILABLE },
            )
        }
        val permissions = PermissionGroup.entries.map { group ->
            val granted = apps.filter { app -> app.app.grantedPermissions.any { it in group.permissions } }
            PermissionGroupEntry(group, granted)
        }
        return CapabilityView(special, permissions)
    }
}

/** A change to the user's finding marks (OD-046). */
sealed interface MarkChange {
    /** Marks [finding] about [app] as reviewed or dismissed, tied to the app's signer and the finding's evidence. */
    data class Mark(val app: ScannedApp, val finding: Finding, val status: MarkStatus) : MarkChange

    /** Removes the mark of one finding ("Undo"). */
    data class Unmark(val findingId: String) : MarkChange

    /** "Reset reviewed findings": every mark is removed. */
    data object ResetAll : MarkChange
}

/**
 * Applies a [MarkChange] (OD-046). A mark stores the app's signer digest, the finding's evidence fingerprint, and
 * the local day it was set; if the signer or the evidence later changes, the mark no longer applies.
 */
class UpdateFindingMarksUseCase @Inject constructor(
    private val marks: FindingMarkRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(change: MarkChange) {
        when (change) {
            is MarkChange.Mark -> marks.save(
                FindingMark(
                    findingId = change.finding.id,
                    status = change.status,
                    signerDigest = change.app.app.signerDigest,
                    evidenceFingerprint = change.finding.evidenceFingerprint(),
                    markedOn = clock.now().atZone(clock.zone()).toLocalDate(),
                ),
            )

            is MarkChange.Unmark -> marks.remove(listOf(change.findingId))

            MarkChange.ResetAll -> marks.removeAll()
        }
    }
}
