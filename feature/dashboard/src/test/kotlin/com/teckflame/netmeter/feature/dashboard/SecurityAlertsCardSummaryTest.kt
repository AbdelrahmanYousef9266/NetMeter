package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V07-013 (UI-SCR-001 V0.7, OD-072): the Security Alerts card's lines are the alert center's counts (active
 * findings by classification, and marked findings), from the last checks only; counts only, never a badge.
 */
class SecurityAlertsCardSummaryTest {
    private fun scanned(packageName: String, vararg on: SpecialAccess, debuggable: Boolean = false): ScannedApp {
        val app = app(
            packageName = packageName,
            installer = fromFile,
            specialAccess = access(*on),
            debuggable = debuggable,
        )
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, TestFindingRules.app.evaluate(app, source, scanTime))
    }

    private val monitor = scanned("test.app.monitor", SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS)
    private val debug = scanned("test.app.debug", debuggable = true)
    private val plain = scanned("test.app.plain")

    private fun check(open: Boolean): NetworkSecurityCheck {
        val snapshot = if (open) NetworkSecurityTestData.openWifi else NetworkSecurityTestData.homeWifi
        return NetworkSecurityCheck(snapshot, TestFindingRules.network.evaluate(snapshot, scanTime))
    }

    private fun summary(vararg apps: ScannedApp, open: Boolean = true) =
        SecurityAlertsCardSummary.of(SecurityAlerts.of(AppScan(scanTime, apps.toList(), 0), check(open)))

    @Test
    fun beforeAnyCheckItSaysWhatItChecks() {
        assertEquals(SecurityAlertsCardSummary.NotChecked, SecurityAlertsCardSummary.of(null))
        assertEquals(
            listOf(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_not_checked)),
            SecurityAlertsCardSummary.NotChecked.parts(),
        )
    }

    @Test
    fun aNetworkCheckAloneIsNotEnough() {
        assertEquals(
            SecurityAlertsCardSummary.NotChecked,
            SecurityAlertsCardSummary.of(SecurityAlerts.of(null, check(open = true))),
        )
    }

    @Test
    fun countsByClassification() {
        val summary = summary(monitor, debug)
        assertEquals(SecurityAlertsCardSummary.Counts(1, 2, 0), summary)
        assertEquals(
            listOf(
                SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_review, 1),
                SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_info, 2),
            ),
            summary.parts(),
        )
    }

    @Test
    fun markedFindingsCountTogetherAndLeaveTheActiveCounts() {
        val reviewed = debug.copy(findings = debug.findings.map { it.withStatus(FindingStatus.REVIEWED) })
        val dismissed = monitor.copy(findings = monitor.findings.map { it.withStatus(FindingStatus.DISMISSED) })
        val summary = summary(reviewed, dismissed, open = false)
        assertEquals(SecurityAlertsCardSummary.Counts(0, 0, 2), summary)
        assertEquals(
            listOf(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_marked, 2)),
            summary.parts(),
        )
    }

    /**
     * V0.9 step 8 (OD-096; owner decisions): "New since your last visit (n)" first, only when n > 0; n counts the
     * active app findings first seen after the last visit; with no last visit recorded it is 0 (no line).
     */
    @Test
    fun theNewLineCountsActiveAppFindingsFirstSeenAfterTheLastVisit() {
        val visit = scanTime.minusSeconds(60)
        val firstSeen = (monitor.findings + debug.findings).associate { it.id to scanTime }
        val baseline =
            BaselineReport(BaselineStatus.CHECKED, 0, emptySet(), 0, emptyList(), 0, 0, 2, firstSeen = firstSeen)
        val reviewed = debug.copy(findings = debug.findings.map { it.withStatus(FindingStatus.REVIEWED) })
        val scan = AppScan(scanTime, listOf(monitor, reviewed), 0, baseline = baseline)
        val alerts = SecurityAlerts.of(scan, check(false))

        val summary = SecurityAlertsCardSummary.of(alerts, visit)
        assertEquals(SecurityAlertsCardSummary.Counts(1, 0, 1, newSinceLastVisit = 1), summary)
        val first = summary.parts().first()
        assertEquals(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_new, 1), first)

        val noVisit = SecurityAlertsCardSummary.of(alerts, null)
        assertEquals(0, (noVisit as SecurityAlertsCardSummary.Counts).newSinceLastVisit)
        assertTrue(noVisit.parts().none { it.text == R.string.feature_dashboard_security_alerts_new })
        val afterVisit = SecurityAlertsCardSummary.of(alerts, scanTime)
        assertTrue(afterVisit.parts().none { it.text == R.string.feature_dashboard_security_alerts_new })
    }

    /** V0.7 step 11c: a partial scan that counted nothing asks to check again, never "No findings". */
    @Test
    fun aPartialScanWithoutCountsAsksToCheckAgain() {
        val partial = AppScan(scanTime, listOf(plain), 0, incompleteApps = 1)
        assertEquals(
            SecurityAlertsCardSummary.NotChecked,
            SecurityAlertsCardSummary.of(SecurityAlerts.of(partial, check(open = false))),
        )
    }

    @Test
    fun noFindingsSaysWhatWasChecked() {
        assertEquals(
            listOf(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_no_findings)),
            summary(plain, open = false).parts(),
        )
    }
}
