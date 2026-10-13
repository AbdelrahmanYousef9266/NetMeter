package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationDisplay
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationStatus
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.CorrelationRules
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
import com.teckflame.netmeter.core.domain.rules.RuleOutcome
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.NETMETER
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * V0.7 step 8 (TC-V07-006, OD-069; RISK-060): the app scan runs the correlation rules once over all apps, on the
 * window before today in the phone's zone (moving at local midnight), never for NetMeter itself; correlation findings
 * are in the scan's apps since step 10 ([CorrelationDisplay]) and in its report; anything the engine kept back
 * fails fast in debug builds and is dropped in release builds.
 */
class ScanCorrelationTest {
    // 23:59:59 on 12 October in Berlin (UTC+2 in October before the change on the 25th).
    private val clock = FakeClock(now = Instant.parse("2026-10-12T21:59:59Z"), zone = CorrelationTestData.zone)
    private val installed = FakeInstalledAppsRepository()
    private val history = FakeBackgroundHistorySource { window ->
        CorrelationTestData.history(SENDING.associateWith { CorrelationTestData.days(7) }, window = window)
    }

    private val microphone = app(packageName = MIC, installer = fromFile, granted = setOf(RECORD_AUDIO))
    private val reader = app(
        packageName = READER,
        installer = fromFile,
        specialAccess = access(SpecialAccess.ACCESSIBILITY),
    )
    private val self = app(packageName = NETMETER, installer = fromFile, granted = setOf(RECORD_AUDIO))

    private fun scanUseCase(
        rules: AppFindingRules = TestFindingRules.app,
        correlation: CorrelationRules = TestFindingRules.correlation,
        rejections: RejectionPolicy = RejectionPolicy.FailFast,
    ) = ScanAppsUseCase(installed, FakeFindingMarkRepository(), clock, rules, correlation, history, rejections)

    private suspend fun scan(useCase: ScanAppsUseCase = scanUseCase()): AppScan =
        (useCase() as DomainResult.Success).value

    /** V0.7 step 10: the switch is on, so the scan shows the correlated findings, and reports them. */
    @Test
    fun correlationFindingsAreShownAndReported() = runTest {
        assertTrue("C findings are shown since step 10", CorrelationDisplay.IN_SCREENS)
        installed.apps = listOf(microphone, reader, self)

        val scan = scan()

        val shown = scan.apps.associate { it.app.packageName to it.findings.map { f -> f.ruleId to f.classification } }
        assertEquals(listOf("C-02" to Classification.INFORMATIONAL), shown.getValue(MIC))
        assertEquals(listOf("R-02" to Classification.SUSPICIOUS), shown.getValue(READER))
        assertEquals(emptyList<Pair<String, Classification>>(), shown.getValue(NETMETER))

        val report = requireNotNull(scan.correlation)
        assertEquals(CorrelationStatus.CHECKED, report.status)
        assertEquals(7, report.storedDays)
        assertEquals(listOf("C-02"), report.created.map { it.ruleId })
        assertEquals("app:$MIC", report.created.single().subject.key)
        val escalated = report.escalated.map { it.ruleId to it.classification }
        assertEquals(listOf("R-02" to Classification.SUSPICIOUS), escalated)
        assertEquals("one history read per scan", 1, history.reads.size)
    }

    @Test
    fun withTheSwitchOnTheCorrelatedFindingsAreShown() {
        val plain = listOf(AppFindings(microphone, SOURCE, emptyList()))
        val correlated = listOf(AppFindings(microphone, SOURCE, TestFindingRules.app.evaluate(reader, SOURCE, NOW)))
        assertEquals(plain, shownFindings(plain, correlated, inScreens = false))
        assertEquals(correlated, shownFindings(plain, correlated, inScreens = true))
    }

    @Test
    fun theWindowIsTheSevenDaysBeforeTodayAndMovesAtLocalMidnight() = runTest {
        installed.apps = listOf(microphone)
        val useCase = scanUseCase()

        scan(useCase)
        clock.now = clock.now.plusSeconds(2) // 00:00:01 on 13 October in Berlin, still 12 October in UTC

        scan(useCase)

        val (before, after) = history.reads
        assertEquals(LocalDate.of(2026, 10, 5), before.from)
        assertEquals(LocalDate.of(2026, 10, 12), before.toExclusive)
        assertEquals(LocalDate.of(2026, 10, 6), after.from)
        assertEquals(LocalDate.of(2026, 10, 13), after.toExclusive)
        assertEquals(CorrelationWindow.before(LocalDate.of(2026, 10, 13), CorrelationTestData.zone), after)
    }

    @Test
    fun withoutUsageAccessNothingIsEmittedAndTheStatusSaysWhy() = runTest {
        installed.apps = listOf(microphone, reader)
        history.history = { BackgroundHistory.NoUsageAccess }

        val report = requireNotNull(scan().correlation)

        assertEquals(CorrelationStatus.NO_USAGE_ACCESS, report.status)
        assertTrue(report.created.isEmpty() && report.escalated.isEmpty())
    }

    @Test
    fun aRejectionFailsFastInDebugBuilds() = runTest {
        installed.apps = listOf(microphone)
        val failing = scanUseCase(rules = rejecting, rejections = RejectionPolicy.FailFast)

        val error = runCatching { failing() }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        val message = error?.message.orEmpty()
        assertTrue("names the rule and reason", message.contains("R-99, reason=ABOVE_CEILING:HIGH_RISK"))
        assertFalse("never the subject", message.contains(MIC))
    }

    @Test
    fun aRejectionIsDroppedInReleaseBuilds() = runTest {
        installed.apps = listOf(microphone)
        history.history = { BackgroundHistory.NoUsageAccess } // only the app rules' (rejected) finding is in play

        val scan = scan(scanUseCase(rules = rejecting, rejections = RejectionPolicy.Drop))

        assertEquals(listOf(MIC), scan.apps.map { it.app.packageName })
        assertTrue("the kept-back finding is not shown", scan.apps.single().findings.isEmpty())
    }

    @Test
    fun aCorrelationRejectionFailsFastToo() = runTest {
        installed.apps = listOf(microphone)
        val correlation = object : CorrelationRules {
            override val ruleIds = setOf("C-02")

            override fun evaluate(apps: List<AppFindings>, history: BackgroundHistory, at: Instant) =
                CorrelationOutcome(CorrelationStatus.CHECKED, 7, 0, apps, listOf(RuleRejection("C-02", "REFUSED")))
        }

        val failing = runCatching { scanUseCase(correlation = correlation)() }.exceptionOrNull()
        val dropped = scan(scanUseCase(correlation = correlation, rejections = RejectionPolicy.Drop))

        assertTrue(failing is IllegalStateException)
        assertEquals(CorrelationStatus.CHECKED, dropped.correlation?.status)
    }

    private val rejecting = object : AppFindingRules {
        override val ruleIds = setOf("R-99")

        override fun check(app: InstalledApp, source: InstallSource, at: Instant) =
            RuleOutcome(emptyList(), listOf(RuleRejection("R-99", "ABOVE_CEILING:HIGH_RISK")))
    }

    private companion object {
        const val MIC = "test.app.microphone"
        const val READER = "test.app.reader"
        const val RECORD_AUDIO = "android.permission.RECORD_AUDIO"
        val SENDING = listOf(MIC, READER, NETMETER)
        val NOW: Instant = Instant.parse("2026-10-12T12:00:00Z")
        val SOURCE = InstallSourceClassifier.classify(app(installer = fromFile))
    }
}
