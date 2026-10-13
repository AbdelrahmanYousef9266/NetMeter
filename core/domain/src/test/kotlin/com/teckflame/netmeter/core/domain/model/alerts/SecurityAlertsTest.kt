package com.teckflame.netmeter.core.domain.model.alerts

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V07-011 (logic; FR-ALERT-001 as amended, OD-071..OD-073): the alerts of the last app scan and the last network
 * check in one list, the most serious first; counts by classification and by mark; nothing before either check.
 */
class SecurityAlertsTest {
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
    private val openWifi = NetworkSecurityCheck(
        NetworkSecurityTestData.openWifi,
        TestFindingRules.network.evaluate(NetworkSecurityTestData.openWifi, scanTime),
    )

    @Test
    fun nothingBeforeEitherCheck() {
        assertNull(SecurityAlerts.of(null, null))
    }

    @Test
    fun appAndNetworkFindingsInOneListMostSeriousFirst() {
        val alerts = requireNotNull(SecurityAlerts.of(AppScan(scanTime, listOf(debug, monitor), 0), openWifi))

        assertEquals(Classification.SUSPICIOUS, alerts.alerts.first().finding.classification)
        assertEquals("R-01", alerts.alerts.first().finding.ruleId)
        assertEquals(setOf(AlertArea.APPS, AlertArea.NETWORK), alerts.alerts.map { it.area }.toSet())
        assertEquals(1, alerts.reviewRecommended)
        assertEquals(alerts.alerts.size - 1, alerts.forYourInformation)
        assertTrue(alerts.appsChecked && alerts.networkChecked && alerts.onWifi)
        val order = alerts.alerts.map { it.finding.classification }
        assertEquals("never a less serious one first", order.sortedDescending(), order)
    }

    @Test
    fun theOrderDoesNotDependOnTheScanOrder() {
        val one = SecurityAlerts.of(AppScan(scanTime, listOf(debug, monitor), 0), openWifi)
        val two = SecurityAlerts.of(AppScan(scanTime, listOf(monitor, debug), 0), openWifi)
        assertEquals(one?.alerts?.map { it.finding.id }, two?.alerts?.map { it.finding.id })
    }

    @Test
    fun marksCountByStatusAndCarryTheirDay() {
        val day = LocalDate.of(2026, 10, 9)
        val reviewed = debug.copy(findings = debug.findings.map { it.withStatus(FindingStatus.REVIEWED) })
        val markedOn = mapOf(reviewed.findings.single().id to day)
        val scan = AppScan(scanTime, listOf(reviewed, monitor), 0, markedOn = markedOn)

        val alerts = requireNotNull(SecurityAlerts.of(scan, null))

        assertEquals(1, alerts.reviewed)
        assertEquals(0, alerts.dismissed)
        assertEquals(0, alerts.forYourInformation)
        val marked = alerts.alerts.filterIsInstance<Alert.AppAlert>()
            .single { it.finding.status == FindingStatus.REVIEWED }
        assertEquals(day, marked.markedOn)
        assertFalse("no network check yet", alerts.networkChecked)
    }

    @Test
    fun aNetworkCheckAloneGivesNetworkAlertsOnly() {
        val alerts = requireNotNull(SecurityAlerts.of(null, openWifi))
        assertTrue(alerts.alerts.all { it is Alert.NetworkAlert })
        assertFalse(alerts.appsChecked)
        assertNull(alerts.correlation)
    }
}
