package com.teckflame.netmeter.core.domain.model.alerts

import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationReport
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import java.time.Instant
import java.time.LocalDate

/*
 * Security Alerts (UI-SCR-060; FR-ALERT-001..003 as amended; V0.7 Plan §7, OD-071..OD-073): every finding of the last
 * app scan and the last network check of this process, in one list. Alerts are not stored: they are built from the
 * current checks (OD-071); only the app findings' marks are stored (OD-046). Nothing here reads Android.
 */

/** Where a finding comes from: the alert center's area filter. */
enum class AlertArea { APPS, NETWORK }

/** One finding of the alert center. */
sealed interface Alert {
    val finding: Finding
    val area: AlertArea

    /** An app finding, with its scanned app and the day the user marked it (when the mark applies). */
    data class AppAlert(override val finding: Finding, val app: ScannedApp, val markedOn: LocalDate?) : Alert {
        override val area: AlertArea get() = AlertArea.APPS
    }

    /** A finding about the connected Wi-Fi network; it can never be marked (no network identity, OD-059). */
    data class NetworkAlert(override val finding: Finding) : Alert {
        override val area: AlertArea get() = AlertArea.NETWORK
    }
}

/**
 * The alert center's content: [alerts] in their order (the most serious classification first, then the most recent
 * `lastSeen`, then the rule and the subject, so the order never depends on the scan order); whether each check has run
 * in this process ([appsChecked], [networkChecked]) and whether the network check saw Wi-Fi ([onWifi]); the
 * correlation's status ([correlation]) for the screen to state; how many apps the last scan couldn't read fully
 * ([incompleteApps], V0.7 step 11c: the screen says so and never shows such a result as complete). V0.9 step 8: each
 * app finding's first-seen time ([firstSeen]) and the apps still learning their baseline ([learningApps]).
 */
data class SecurityAlerts(
    val alerts: List<Alert>,
    val appsChecked: Boolean,
    val networkChecked: Boolean,
    val onWifi: Boolean,
    val correlation: CorrelationReport?,
    val incompleteApps: Int = 0,
    val firstSeen: Map<String, Instant> = emptyMap(),
    val learningApps: Int = 0,
) {
    /**
     * The ids of the alerts "new since" [lastVisit] (OD-096, V0.9 Plan §6): active app findings first seen after it.
     * No last visit recorded (after the upgrade, or after Delete all): none (owner decision, 2026-10-14). Network
     * findings are never new (no first-seen time, OD-059).
     */
    fun newSince(lastVisit: Instant?): Set<String> {
        if (lastVisit == null) return emptySet()
        return alerts.filter { alert ->
            val seen = firstSeen[alert.finding.id]
            alert is Alert.AppAlert && alert.finding.status == FindingStatus.ACTIVE && seen != null &&
                seen.isAfter(lastVisit)
        }.map { it.finding.id }.toSet()
    }

    private val active: List<Alert> get() = alerts.filter { it.finding.status == FindingStatus.ACTIVE }

    /** Active findings classified Suspicious ("Review recommended"). */
    val reviewRecommended: Int get() = active.count { it.finding.classification == Classification.SUSPICIOUS }

    /** Active findings classified Informational ("For your information"). */
    val forYourInformation: Int get() = active.count { it.finding.classification == Classification.INFORMATIONAL }

    val reviewed: Int get() = alerts.count { it.finding.status == FindingStatus.REVIEWED }

    val dismissed: Int get() = alerts.count { it.finding.status == FindingStatus.DISMISSED }

    companion object {
        /** The alerts of [scan] and [check]; null when neither check has run in this process. */
        fun of(scan: AppScan?, check: NetworkSecurityCheck?): SecurityAlerts? {
            if (scan == null && check == null) return null
            val apps = scan?.apps.orEmpty().flatMap { app ->
                app.findings.map { Alert.AppAlert(it, app, scan?.markedOn?.get(it.id)) }
            }
            val network = check?.findings.orEmpty().map { Alert.NetworkAlert(it) }
            return SecurityAlerts(
                alerts = (apps + network).sortedWith(ORDER),
                appsChecked = scan != null,
                networkChecked = check != null,
                onWifi = check?.snapshot?.transport == NetworkSecurityTransport.WIFI,
                correlation = scan?.correlation,
                incompleteApps = scan?.incompleteApps ?: 0,
                firstSeen = scan?.baseline?.firstSeen.orEmpty(),
                learningApps = scan?.baseline?.learningPackages?.size ?: 0,
            )
        }

        private val ORDER: Comparator<Alert> = compareByDescending<Alert> { it.finding.classification }
            .thenByDescending { it.finding.lastSeen }
            .thenBy { it.finding.ruleId }
            .thenBy { it.finding.subject.key }
    }
}
