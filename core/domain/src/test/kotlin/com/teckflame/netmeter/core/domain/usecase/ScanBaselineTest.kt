package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeBaselineAnchorRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeSeenFindingRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.9 step 7 (TC-V09-009 scan part, TC-V09-010 scan part; FR-PRIVACY-006, FR-BASELINE-002, -004; OD-092, OD-093,
 * OD-096; RISK-070): B-01 inside the app scan, end to end with fakes and the real rules. Window index 30 is
 * yesterday (the evaluation day); a steady app sends 2 MB a day, an unusual one 60 MB on the last two days.
 * Package names `test.scan.*` only.
 */
class ScanBaselineTest {
    private val clock = FakeClock(now = Instant.parse("2026-10-14T12:00:00Z"), zone = ZoneId.of("UTC"))
    private val today = LocalDate.of(2026, 10, 14)
    private val from = today.minusDays(31).toEpochDay()

    private val installed = FakeInstalledAppsRepository()
    private val marks = FakeFindingMarkRepository()
    private val anchors = FakeBaselineAnchorRepository()
    private val seen = FakeSeenFindingRepository()
    private val correlationHistory = FakeBackgroundHistorySource()

    /** Per package: bytes sent on window indices (no entry: no row that day). */
    private var days: Map<String, Map<Int, Long>> = emptyMap()
    private var historyFails = false
    private val baselineHistory = BaselineHistorySource { window ->
        if (historyFails) return@BaselineHistorySource BaselineHistory.Unreadable
        val start = window.from.toEpochDay()
        val rows = days.flatMap { (name, sent) ->
            sent.map { (index, bytes) -> AppDaySent(name, start + index, bytes) }
        }
        BaselineHistory.Days.of(window, rows, days.mapValues { (_, sent) -> start + sent.keys.min() })
    }
    private val covered = CoveredRangeSource { CoveredRange(from, from + 30, from) }

    private fun baselineScan() = BaselineScan(TestFindingRules.baseline, baselineHistory, covered, anchors, seen, clock)

    private fun useCase(apps: InstalledAppsRepository = installed) = ScanAppsUseCase(
        apps,
        marks,
        clock,
        TestFindingRules.app,
        TestFindingRules.correlation,
        correlationHistory,
        baseline = baselineScan(),
    )

    private suspend fun scan(apps: InstalledAppsRepository = installed): AppScan =
        (useCase(apps)() as DomainResult.Success).value

    private fun steady(quiet: Long = 2 * MB) = (0..30).associateWith { quiet }

    private fun unusual() = steady() + mapOf(29 to 60 * MB, 30 to 60 * MB)

    private fun AppScan.b01(name: String): Finding? =
        apps.single { it.app.packageName == name }.findings.singleOrNull { it.ruleId == "B-01" }

    @Test
    fun anUnusualAppGetsB01InTheScanAndASeenRow() = runTest {
        installed.apps = listOf(app(packageName = UNUSUAL), app(packageName = QUIET))
        days = mapOf(UNUSUAL to unusual(), QUIET to steady())

        val scan = scan()

        val finding = requireNotNull(scan.b01(UNUSUAL))
        assertNull(scan.b01(QUIET))
        val report = requireNotNull(scan.baseline)
        assertEquals(BaselineStatus.CHECKED, report.status)
        assertEquals(2, report.evaluated)
        assertEquals(listOf(finding), report.created)
        assertEquals(clock.now, seen.current[finding.id])
        assertEquals("one row per app finding shown", scan.apps.sumOf { it.findings.size }, report.seenRows)
        assertEquals(seen.current.size, report.seenRows)
    }

    @Test
    fun anActiveC02SuppressesB01AndIsCounted() = runTest {
        val microphone = app(packageName = MIC, installer = fromFile, granted = setOf(RECORD_AUDIO))
        installed.apps = listOf(microphone)
        days = mapOf(MIC to unusual())
        correlationHistory.history = { window ->
            CorrelationTestData.history(mapOf(MIC to CorrelationTestData.days(7)), window = window)
        }

        val scan = scan()

        val findings = scan.apps.single().findings.map { it.ruleId }
        assertTrue("C-02 shown: $findings", "C-02" in findings)
        assertTrue("no B-01 next to an active C-02: $findings", "B-01" !in findings)
        assertEquals(1, scan.baseline?.suppressedByCorrelation)
    }

    @Test
    fun learningAppsAreNamedAndGetNoB01() = runTest {
        installed.apps = listOf(app(packageName = NEW))
        days = mapOf(NEW to (20..30).associateWith { if (it >= 29) 60 * MB else 2 * MB })

        val scan = scan()

        assertNull(scan.b01(NEW))
        assertEquals(setOf(NEW), scan.baseline?.learningPackages)
    }

    @Test
    fun firstSightWritesAnAnchorOnTheFirstStoredDayInOneWrite() = runTest {
        installed.apps =
            listOf(app(packageName = UNUSUAL), app(packageName = QUIET), app(packageName = PRE, preinstalled = true))
        days = mapOf(UNUSUAL to unusual(), QUIET to (5..30).associateWith { 2 * MB }, PRE to steady())

        val scan = scan()

        assertEquals(
            listOf(
                BaselineAnchor(QUIET, LocalDate.ofEpochDay(from + 5), AppSecurityTestData.SIGNER, AnchorReason.FIRST),
                BaselineAnchor(UNUSUAL, LocalDate.ofEpochDay(from), AppSecurityTestData.SIGNER, AnchorReason.FIRST),
            ),
            anchors.current,
        )
        assertEquals("pre-installed apps are out of scope: no anchor", 2, scan.baseline?.anchorsWritten)
        assertEquals(1, anchors.saves)
        assertTrue("an unchanged anchor is not written again", scan().baseline?.anchorsWritten == 0)
    }

    @Test
    fun aSignerChangeWithBothSignersKnownStartsLearningAtOnce() = runTest {
        anchors.save(listOf(BaselineAnchor(UNUSUAL, LocalDate.ofEpochDay(from), OLD_SIGNER, AnchorReason.FIRST)))
        installed.apps = listOf(app(packageName = UNUSUAL))
        days = mapOf(UNUSUAL to unusual())

        val scan = scan()

        assertNull("the new publisher's app is learning, not unusual", scan.b01(UNUSUAL))
        assertEquals(setOf(UNUSUAL), scan.baseline?.learningPackages)
        val moved = BaselineAnchor(UNUSUAL, today, AppSecurityTestData.SIGNER, AnchorReason.SIGNER)
        assertEquals(listOf(moved), anchors.current)
    }

    @Test
    fun anUnknownSignerNeverMovesTheAnchor() = runTest {
        anchors.save(listOf(BaselineAnchor(UNUSUAL, LocalDate.ofEpochDay(from), OLD_SIGNER, AnchorReason.FIRST)))
        installed.apps = listOf(app(packageName = UNUSUAL, signer = ""))
        days = mapOf(UNUSUAL to unusual())

        val scan = scan()

        assertTrue("still evaluated on its history: B-01", scan.b01(UNUSUAL) != null)
        assertEquals(LocalDate.ofEpochDay(from), anchors.current.single().day)
    }

    @Test
    fun anchorsGoOnlyForAppsMissingFromAReadPackageList() = runTest {
        anchors.save(
            listOf(
                BaselineAnchor(GONE, LocalDate.ofEpochDay(from), "s", AnchorReason.FIRST),
                BaselineAnchor(UNREAD, LocalDate.ofEpochDay(from), "s", AnchorReason.RESET),
            ),
        )
        installed.apps = listOf(app(packageName = QUIET))
        installed.listedWithoutInfo = setOf(UNREAD) // listed but not read: a partial scan
        days = mapOf(QUIET to steady())

        val scan = scan()

        assertEquals(setOf(UNREAD, QUIET), anchors.current.map { it.packageName }.toSet())
        assertEquals(1, scan.baseline?.anchorsRemoved)
    }

    @Test
    fun seenRowsStayOnAPartialScanAndGoOnACompleteOne() = runTest {
        installed.apps = listOf(app(packageName = UNUSUAL))
        days = mapOf(UNUSUAL to unusual())
        val b01 = requireNotNull(scan().b01(UNUSUAL))
        assertTrue(b01.id in seen.current)

        days = mapOf(UNUSUAL to steady()) // the condition lapses
        installed.readFailures = setOf(UNUSUAL) // and the scan is partial
        scan()
        assertTrue("partial scan: kept", b01.id in seen.current)

        installed.readFailures = emptySet()
        scan()
        assertTrue("complete scan: removed", b01.id !in seen.current)

        days = mapOf(UNUSUAL to unusual())
        clock.now = clock.now.plusSeconds(60)
        scan()
        assertEquals("back again: new again, with this scan's time", clock.now, seen.current[b01.id])
    }

    @Test
    fun aB01MarkIsKeptWhileItsFindingIsAbsent() = runTest {
        installed.apps = listOf(app(packageName = UNUSUAL))
        days = mapOf(UNUSUAL to steady())
        val id = Finding.stableId("B-01", Subject.App(UNUSUAL))
        marks.save(FindingMark(id, MarkStatus.REVIEWED, AppSecurityTestData.SIGNER, "fingerprint", today))

        scan()

        assertEquals("an installed app's absent B-01 keeps its mark (11c)", listOf(id), marks.current.keys.toList())
    }

    @Test
    fun netMeterItselfAndAnUnreadableHistoryGiveNothing() = runTest {
        installed.apps = listOf(app(packageName = AppSecurityTestData.NETMETER))
        days = mapOf(AppSecurityTestData.NETMETER to unusual())
        val own = scan()
        assertTrue(own.apps.single().findings.isEmpty())
        assertEquals(0, own.baseline?.evaluated)
        assertTrue(anchors.current.isEmpty())

        historyFails = true
        installed.apps = listOf(app(packageName = UNUSUAL))
        val unreadable = scan()
        assertEquals(BaselineStatus.HISTORY_UNREADABLE, unreadable.baseline?.status)
        assertNull(unreadable.b01(UNUSUAL))
    }

    /** RISK-070: the baseline's read starts before the inventory and doesn't wait for it. */
    @Test
    fun theBaselineReadRunsConcurrentlyWithTheInventory() = runTest {
        installed.apps = listOf(app(packageName = UNUSUAL))
        days = mapOf(UNUSUAL to unusual())
        val baselineRead = CompletableDeferred<Unit>()
        val waiting = object : InstalledAppsRepository by installed {
            override suspend fun inventory(): AppInventory {
                baselineRead.await() // completes only if the baseline read runs while the inventory waits
                return installed.inventory()
            }
        }
        val signalling = BaselineHistorySource { window ->
            baselineHistory.read(window).also {
                baselineRead.complete(Unit)
            }
        }
        val scan = ScanAppsUseCase(
            waiting,
            marks,
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            correlationHistory,
            baseline = BaselineScan(TestFindingRules.baseline, signalling, covered, anchors, seen, clock),
        )()

        assertTrue(((scan as DomainResult.Success).value).b01(UNUSUAL) != null)
    }

    @Test
    fun withoutABaselineTheScanIsAsInV07() = runTest {
        installed.apps = listOf(app(packageName = UNUSUAL))
        val scan = (
            ScanAppsUseCase(
                installed,
                marks,
                clock,
                TestFindingRules.app,
                TestFindingRules.correlation,
                correlationHistory,
            )() as DomainResult.Success
            ).value
        assertNull(scan.baseline)
        assertEquals(0L, scan.timings?.baselineReadMs)
    }

    private companion object {
        const val MB = 1_000_000L
        const val RECORD_AUDIO = "android.permission.RECORD_AUDIO"
        const val OLD_SIGNER = "0f1e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0"
        const val UNUSUAL = "test.scan.unusual"
        const val QUIET = "test.scan.quiet"
        const val NEW = "test.scan.new"
        const val MIC = "test.scan.microphone"
        const val PRE = "test.scan.preinstalled"
        const val GONE = "test.scan.gone"
        const val UNREAD = "test.scan.unread"
    }
}
