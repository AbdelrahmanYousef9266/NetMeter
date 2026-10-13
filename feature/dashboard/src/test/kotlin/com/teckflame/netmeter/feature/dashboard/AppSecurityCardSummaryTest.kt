package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TC-V05-013 (dashboard part; UI-SCR-001 V0.5): the App Security card's counts match App Security's list sections
 * for the same scan; "Review recommended ({n})" appears only with an active R-01 finding; before any scan the card
 * asks to check, after a scan without findings it says so.
 */
class AppSecurityCardSummaryTest {
    private fun scanned(app: InstalledApp): ScannedApp {
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, TestFindingRules.app.evaluate(app, source, scanTime))
    }

    private val r01 = scanned(
        app(
            packageName = "com.example.reader",
            installer = fromFile,
            specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
            debuggable = true,
        ),
    )
    private val info = scanned(app(packageName = "com.example.debug", debuggable = true))
    private val oldTarget = scanned(app(packageName = "com.example.old", targetSdk = 22))
    private val plain = scanned(app(packageName = "com.example.plain"))

    private fun ScannedApp.marked(status: FindingStatus) = copy(findings = findings.map { it.withStatus(status) })

    @Test
    fun beforeAnyScanTheCardAsksToCheck() {
        assertEquals(AppSecurityCardSummary.NotChecked, AppSecurityCardSummary.of(null))
        assertEquals(
            listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_not_checked)),
            AppSecurityCardSummary.NotChecked.parts(),
        )
    }

    @Test
    fun countsMatchTheListSections() {
        val dismissed = scanned(app(packageName = "x", debuggable = true)).marked(FindingStatus.DISMISSED)
        val scan = AppScan(scanTime, listOf(r01, info, oldTarget, plain, dismissed), 0)

        val summary = AppSecurityCardSummary.of(scan) as AppSecurityCardSummary.Counts

        assertEquals("apps with an active R-01 finding", 1, summary.reviewRecommended)
        assertEquals("apps whose most serious active finding is Informational", 2, summary.forYourInformation)
        assertEquals("marked findings", 1, summary.marked)
        assertEquals(
            listOf(
                AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_review, 1),
                AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_info, 2),
                AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_marked, 1),
            ),
            summary.parts(),
        )
    }

    @Test
    fun reviewRecommendedOnlyWithAnActiveR01Finding() {
        val noR01 = AppSecurityCardSummary.of(AppScan(scanTime, listOf(info), 0))
        assertEquals(
            listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_info, 1)),
            noR01.parts(),
        )

        val r01Reviewed = AppSecurityCardSummary.of(AppScan(scanTime, listOf(r01.marked(FindingStatus.REVIEWED)), 0))
        assertEquals(
            listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_marked, 2)),
            r01Reviewed.parts(),
        )
    }

    @Test
    fun aScanWithoutFindingsSaysSo() {
        assertEquals(
            listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_no_findings)),
            AppSecurityCardSummary.of(AppScan(scanTime, listOf(plain), 0)).parts(),
        )
    }

    /** V0.7 step 11c: a partial scan that counted nothing asks to check again, never "No findings". */
    @Test
    fun aPartialScanWithoutCountsAsksToCheckAgain() {
        assertEquals(
            AppSecurityCardSummary.NotChecked,
            AppSecurityCardSummary.of(AppScan(scanTime, listOf(plain), 0, incompleteApps = 1)),
        )
    }
}
