package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * V0.7 step 11g: the scan searches the package list only for marks whose finding is absent, and stops when it found
 * them all; the 11c/11e result is the same: among many listed apps, an absent mark of an installed app (found late in
 * the list) is kept, the mark of an uninstalled app is removed, and present marks apply.
 */
class AbsentMarkSearchTest {
    private val clock = FakeClock()
    private val many = List(LISTED) { app(packageName = "test.app.listed$it") }
    private val notifier = app(
        packageName = "test.app.notifier",
        specialAccess = access(SpecialAccess.NOTIFICATION_ACCESS),
    )
    private val debug = app(packageName = "test.app.debug", debuggable = true)
    private val installed = FakeInstalledAppsRepository()
    private val marks = FakeFindingMarkRepository()
    private val scan = ScanAppsUseCase(
        installed,
        marks,
        clock,
        TestFindingRules.app,
        TestFindingRules.correlation,
        FakeBackgroundHistorySource(),
    )

    private fun mark(app: InstalledApp, ruleId: String): FindingMark {
        val finding = TestFindingRules.app.evaluate(app, InstallSourceClassifier.classify(app), clock.now())
            .single { it.ruleId == ruleId }
        return FindingMark(finding.id, MarkStatus.REVIEWED, app.signerDigest, finding.evidenceFingerprint(), DAY)
    }

    @Test
    fun anAbsentMarkFoundLateIsKeptAnUninstalledAppsMarkIsRemoved() = runTest {
        val notifierMark = mark(notifier, "R-04")
        val debugMark = mark(debug, "R-08")
        marks.save(notifierMark)
        marks.save(debugMark)
        // The notifier is listed last and its access is off (finding absent); the debug app is uninstalled.
        installed.apps = many + notifier.copy(specialAccess = access())

        (scan() as DomainResult.Success).value

        assertEquals(listOf(notifierMark), marks.marks())
    }

    @Test
    fun withoutAbsentMarksNothingIsRemovedAndMarksApply() = runTest {
        val debugMark = mark(debug, "R-08")
        marks.save(debugMark)
        installed.apps = many + debug

        val result = (scan() as DomainResult.Success).value

        assertEquals(listOf(debugMark), marks.marks())
        assertEquals(
            MarkStatus.REVIEWED.findingStatus,
            result.apps.single { it.app.packageName == debug.packageName }.findings.single().status,
        )
    }

    private companion object {
        const val LISTED = 500
        val DAY: LocalDate = LocalDate.of(2026, 10, 13)
    }
}
