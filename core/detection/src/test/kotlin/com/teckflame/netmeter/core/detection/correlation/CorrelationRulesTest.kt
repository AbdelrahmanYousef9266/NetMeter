package com.teckflame.netmeter.core.detection.correlation

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SignedFinding
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.applyMarks
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationStatus
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData.N
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData.T
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData.days
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData.history
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V07-006 (FR-PRIVACY-004, OD-069, OD-077): C-01 and C-02, table-driven. The threshold at T, N − 1 against N days,
 * the edges of the 7-day window and the move across midnight, gaps, shared user IDs, every install-source group, every
 * status, C-01's escalation only through `Finding.escalate` with "what changed", and level 3 at most.
 */
class CorrelationRulesTest {
    private val at = CorrelationTestData.window.end.plusSeconds(HALF_DAY)

    @Test
    fun constantsAreTheDecidedOnes() {
        assertEquals(T, CorrelationRuleSet.THRESHOLD_BYTES)
        assertEquals(N, CorrelationRuleSet.MIN_DAYS)
        assertEquals(7, CorrelationWindow.DAYS)
        assertEquals(listOf("C-01" to 1, "C-02" to 1), CorrelationRuleSet.all.map { it.id to it.version })
    }

    @Test
    fun aDayCountsAtTheThresholdNotBelowIt() {
        val table = listOf(T - 1 to false, T to true, T + 1 to true, 0L to false, Long.MAX_VALUE / 8 to true)
        table.forEach { (bytes, fires) ->
            val outcome = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(N, bytes))))
            assertEquals("$bytes bytes on $N days", fires, outcome.c02().isNotEmpty())
        }
    }

    @Test
    fun itNeedsNDaysNotNMinusOne() {
        (0..7).forEach { counting ->
            val outcome = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(counting))))
            assertEquals("$counting counting days", counting >= N, outcome.c02().isNotEmpty())
            assertEquals(CorrelationStatus.CHECKED, outcome.status)
            outcome.c02().singleOrNull()?.let { assertEquals("$counting", it.explanation.summary.args["days"]) }
        }
    }

    @Test
    fun theWindowIsTheSevenDaysBeforeTodayAndMovesAtMidnight() {
        val today = CorrelationTestData.today
        val window = CorrelationWindow.before(today, CorrelationTestData.zone)
        assertEquals(today.minusDays(7), window.from)
        assertEquals(today, window.toExclusive)
        // Counting days on the window's first and last day and one in between: exactly N.
        val inside = listOf(today.minusDays(7), today.minusDays(4), today.minusDays(1))
        // Today (not complete) and the day before the window never count, however much was sent.
        val outside = listOf(today, today.minusDays(8))
        val rows = (inside + outside).map { row("test.app.m", it, T) }
        val fires = run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(window, rows))
        assertEquals(1, fires.c02().size)
        assertEquals("3", fires.c02().single().explanation.summary.args["days"])

        // After midnight the window is one day later: the first day leaves it, today becomes its last day.
        val tomorrow = CorrelationWindow.before(today.plusDays(1), CorrelationTestData.zone)
        val next = run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(tomorrow, rows))
        val moved = CorrelationRuleSet.qualifyingDays(BackgroundHistory.Days.of(tomorrow, rows), "test.app.m")
        assertEquals("today − 7 left, today joined", 3, moved)
        assertEquals(1, next.c02().size)
        val dayAfter = CorrelationWindow.before(today.plusDays(2), CorrelationTestData.zone)
        val later = run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(dayAfter, rows.filter { it.day != today }))
        assertTrue("two days left: below N", later.c02().isEmpty())
    }

    @Test
    fun aGapCannotCountAndFewStoredDaysGiveAStatus() {
        // Counting bytes on 3 days, but one of them has no stored row at all: a gap, not a counting day.
        val gap = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(N)), gaps = setOf(0)))
        assertTrue(gap.c02().isEmpty())
        assertEquals(6, gap.storedDays)
        // Gaps elsewhere do not matter.
        val elsewhere = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(N)), gaps = setOf(5, 6)))
        assertEquals(1, elsewhere.c02().size)
        assertEquals(5, elsewhere.storedDays)
    }

    @Test
    fun everyStatusEmitsNothingButChecked() {
        val app = mic("test.app.m")
        val sent = mapOf("test.app.m" to days(7, T * 100))
        val table = listOf(
            Triple(BackgroundHistory.NoUsageAccess, CorrelationStatus.NO_USAGE_ACCESS, 0),
            Triple(BackgroundHistory.Unreadable, CorrelationStatus.HISTORY_UNREADABLE, 0),
            Triple(history(sent, gaps = (0..6).toSet()), CorrelationStatus.NO_HISTORY, 0),
            Triple(history(sent, gaps = (1..6).toSet()), CorrelationStatus.NOT_ENOUGH_HISTORY, 1),
            Triple(history(sent, gaps = (2..6).toSet()), CorrelationStatus.NOT_ENOUGH_HISTORY, 2),
            Triple(history(sent, gaps = (3..6).toSet()), CorrelationStatus.CHECKED, 3),
            Triple(history(sent), CorrelationStatus.CHECKED, 7),
        )
        table.forEach { (input, status, stored) ->
            val outcome = run(listOf(app), input)
            assertEquals("$input", status, outcome.status)
            assertEquals("$input", stored, outcome.storedDays)
            assertEquals("$input", status == CorrelationStatus.CHECKED, outcome.c02().isNotEmpty())
            if (status != CorrelationStatus.CHECKED) assertEquals("nothing emitted", listOf(app), outcome.apps)
        }
    }

    @Test
    fun onlyAppsNeitherPreinstalledNorFromAStoreAreInScope() {
        val sent = mutableMapOf<String, List<Long?>>()
        val apps = InstallSourceCategory.entries.flatMap { category ->
            listOf(false, true).map { preinstalled ->
                val name = "test.app.${category.name.lowercase()}.$preinstalled"
                sent[name] = days(7)
                mic(name, category, preinstalled)
            }
        }
        val outcome = run(apps, history(sent))
        val fired = outcome.c02().map { it.subject.key.removePrefix("app:") }.toSet()
        apps.forEach { entry ->
            val inScope = !entry.app.preinstalled && entry.source.category != InstallSourceCategory.APP_STORE
            assertEquals(entry.app.packageName, inScope, entry.app.packageName in fired)
        }
        // "file" (SIDELOADED) and "other source" (RESTORED, WEB_APP, UNKNOWN, PREINSTALLED_OR_OEM by its installer).
        assertEquals(5, fired.size)
    }

    @Test
    fun sharedUserIdAppsAreExcludedAndCounted() {
        val sent = mapOf("test.app.shared" to days(7), "test.app.store" to days(7), "test.app.a11y" to days(7))
        val apps = listOf(
            mic("test.app.shared", sharedUid = true),
            mic("test.app.store", InstallSourceCategory.APP_STORE, sharedUid = true),
            accessibility("test.app.a11y", sharedUid = true),
            entry(AppSecurityTestData.app(packageName = "test.app.plain", sharedUid = true), SIDELOADED),
        )
        val outcome = run(apps, history(sent))
        assertEquals("in scope with a capability, shared UID", 2, outcome.sharedUidExcluded)
        assertEquals(apps, outcome.apps)
        // Without the shared UID the same apps fire.
        val unshared = run(apps.map { it.copy(app = it.app.copy(sharedUid = false)) }, history(sent))
        assertEquals(0, unshared.sharedUidExcluded)
        assertEquals(1, unshared.c02().size)
        assertEquals(1, unshared.escalated().size)
    }

    @Test
    fun categoryRowsAndOtherPackagesNeverMatch() {
        val window = CorrelationTestData.window
        val rows = window.days.flatMap { day ->
            AppCategory.entries.map { DailyAppUsage(day, AppKey.Category(it), WIFI, ZERO, bytes(T * 10)) } +
                row("test.app.other", day, T * 10) + row("test.app.m.suffix", day, T * 10)
        }
        val outcome = run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(window, rows))
        assertEquals(CorrelationStatus.CHECKED, outcome.status)
        assertTrue(outcome.c02().isEmpty())
    }

    @Test
    fun wifiAndMobileAreAddedAndOnlyBytesSentCount() {
        val window = CorrelationTestData.window
        val rows = window.days.flatMap { day ->
            listOf(
                DailyAppUsage(day, AppKey.Package("test.app.m"), WIFI, bytes(T * 10), bytes(T / 2)),
                DailyAppUsage(day, AppKey.Package("test.app.m"), MOBILE, ZERO, ByteCounts(T * 10, T / 2)),
            )
        }
        val outcome = run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(window, rows))
        assertEquals("T/2 on Wi-Fi + T/2 on mobile = T on each day", "7", outcome.c02().single().args()["days"])
        val received = window.days.map { DailyAppUsage(it, AppKey.Package("test.app.m"), WIFI, ZERO, ByteCounts(T, 0)) }
        assertTrue(run(listOf(mic("test.app.m")), BackgroundHistory.Days.of(window, received)).c02().isEmpty())
    }

    @Test
    fun c02FindingIsInformationalAtLevelThreeWithKeysOnly() {
        val table = listOf(
            setOf(MICROPHONE) to "corr_c02_summary_microphone",
            setOf(CAMERA) to "corr_c02_summary_camera",
            setOf(MICROPHONE, CAMERA) to "corr_c02_summary_both",
            setOf(MICROPHONE, CAMERA, "android.permission.ACCESS_FINE_LOCATION") to "corr_c02_summary_both",
            emptySet<String>() to null,
            setOf("android.permission.ACCESS_FINE_LOCATION") to null,
        )
        table.forEach { (granted, summary) ->
            val app = entry(AppSecurityTestData.app(packageName = "test.app.m", granted = granted), SIDELOADED)
            val finding = run(listOf(app), history(mapOf("test.app.m" to days(4)))).c02().singleOrNull()
            if (summary == null) return@forEach assertNull("$granted", finding)
            requireNotNull(finding)
            assertEquals("C-02", finding.ruleId)
            assertEquals(1, finding.ruleVersion)
            assertEquals(Classification.INFORMATIONAL, finding.classification)
            assertEquals(EvidenceLevel.SUSPICIOUS_CORRELATION, finding.evidenceLevel)
            assertEquals(TextKey(summary, ARGS_FOUR), finding.explanation.summary)
            assertEquals(TextKey("corr_c02_why"), finding.explanation.whyClassified)
            assertEquals(TextKey("corr_c02_does_not_prove"), finding.explanation.whatThisDoesNotProve)
            assertNull(finding.explanation.whatChanged)
            val kinds = finding.evidence.map { it.kind }
            assertTrue(EvidenceKind.BACKGROUND_DATA in kinds && EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION in kinds)
            assertTrue(EvidenceKind.INSTALL_SOURCE in kinds)
            assertEquals(granted.count { it in setOf(MICROPHONE, CAMERA) }, kinds.count { it == PERMISSION })
            val background = finding.evidence.single { it.kind == EvidenceKind.BACKGROUND_DATA }
            assertEquals("no count, threshold, or date in the evidence", mapOf("condition" to "met"), background.detail)
            assertEquals(CorrelationTestData.window.start, background.window.start)
            assertEquals(CorrelationTestData.window.end, background.window.end)
        }
    }

    @Test
    fun c01EscalatesR02OnlyThroughEscalateWithWhatChanged() {
        val app = accessibility("test.app.a")
        val r02 = app.findings.single { it.ruleId == "R-02" }
        val outcome = run(listOf(app), history(mapOf("test.app.a" to days(5))))
        val after = outcome.apps.single().findings

        assertEquals("no second finding, no C-01 finding", app.findings.map { it.id }, after.map { it.id })
        val escalated = after.single { it.ruleId == "R-02" }
        assertEquals(r02.id, escalated.id)
        assertEquals(Classification.SUSPICIOUS, escalated.classification)
        assertEquals(EvidenceLevel.SUSPICIOUS_CORRELATION, escalated.evidenceLevel)
        assertEquals(TextKey("corr_c01_what_changed", ARGS_FIVE), escalated.explanation.whatChanged)
        assertEquals(TextKey("corr_c01_summary", ARGS_FIVE), escalated.explanation.summary)
        assertEquals(TextKey("corr_c01_why"), escalated.explanation.whyClassified)
        assertEquals(TextKey("corr_c01_does_not_prove"), escalated.explanation.whatThisDoesNotProve)
        assertTrue("R-02's evidence kept", escalated.evidence.containsAll(r02.evidence))
        assertEquals(r02.evidence.size + 2, escalated.evidence.size)
        assertEquals(r02.firstSeen, escalated.firstSeen)
        assertEquals(r02.ruleVersion, escalated.ruleVersion)
        val correlation = escalated.evidence.single { it.kind == EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION }
        assertEquals(
            mapOf(
                "rule" to "C-01",
                "ruleVersion" to "1",
                "capability" to "accessibility",
                "behaviour" to "BACKGROUND_DATA",
                "condition" to "met",
            ),
            correlation.detail,
        )
        assertTrue(outcome.rejected.isEmpty())

        // Below the condition, R-02 stays exactly as it was.
        val below = run(listOf(app), history(mapOf("test.app.a" to days(N - 1))))
        assertEquals(app.findings, below.apps.single().findings)
    }

    @Test
    fun c01LeavesR01AndAppsWithoutR02Alone() {
        val combination = entry(
            AppSecurityTestData.app(
                packageName = "test.app.r01",
                specialAccess = AppSecurityTestData.access(ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
            ),
            SIDELOADED,
        )
        val other = accessibility("test.app.other", InstallSourceCategory.UNKNOWN)
        val sent = mapOf("test.app.r01" to days(7), "test.app.other" to days(7))
        val outcome = run(listOf(combination, other), history(sent))
        assertEquals(listOf(combination, other), outcome.apps)
        assertEquals(0, outcome.sharedUidExcluded)
    }

    @Test
    fun anAppWithBothCapabilitiesGetsBothOutcomesAndNothingAboveSuspicious() {
        val app = entry(
            AppSecurityTestData.app(
                packageName = "test.app.both",
                granted = setOf(CAMERA),
                specialAccess = AppSecurityTestData.access(SpecialAccess.ACCESSIBILITY),
            ),
            SIDELOADED,
        )
        val outcome = run(listOf(app), history(mapOf("test.app.both" to days(7))))
        val findings = outcome.apps.single().findings
        assertEquals(listOf("R-02", "C-02"), findings.map { it.ruleId })
        assertTrue(findings.all { it.classification <= Classification.SUSPICIOUS })
        assertTrue(findings.all { it.evidenceLevel <= EvidenceLevel.SUSPICIOUS_CORRELATION })
        assertTrue(findings.flatMap { it.evidence }.none { it.level == EvidenceLevel.MALICIOUS_EVIDENCE })
        val keys = findings.flatMap {
            it.explanation.summary.args.keys + it.explanation.whatChanged?.args.orEmpty().keys
        }
        assertTrue("arguments are T, N, and days only", keys.toSet().all { it in ARGS_FIVE.keys })
    }

    @Test
    fun theFingerprintIgnoresTheDayCountButNotTheCapability() {
        val three = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(3)))).c02().single()
        val six = run(listOf(mic("test.app.m")), history(mapOf("test.app.m" to days(6)))).c02().single()
        assertEquals(three.id, six.id)
        assertEquals("days 3 and 6: same fingerprint", three.evidenceFingerprint(), six.evidenceFingerprint())
        assertEquals("3", three.args()["days"])
        assertEquals("6", six.args()["days"])

        val a11y = accessibility("test.app.a")
        val c01Three = run(listOf(a11y), history(mapOf("test.app.a" to days(3)))).escalated().single()
        val c01Six = run(listOf(a11y), history(mapOf("test.app.a" to days(6)))).escalated().single()
        assertEquals(c01Three.evidenceFingerprint(), c01Six.evidenceFingerprint())
        assertEquals("3", c01Three.explanation.whatChanged?.args?.get("days"))
        assertEquals("6", c01Six.explanation.whatChanged?.args?.get("days"))

        val both = entry(
            AppSecurityTestData.app(packageName = "test.app.m", granted = setOf(MICROPHONE, CAMERA)),
            SIDELOADED,
        )
        val bothFinding = run(listOf(both), history(mapOf("test.app.m" to days(3)))).c02().single()
        assertEquals(three.id, bothFinding.id)
        assertNotEquals("microphone only vs both", three.evidenceFingerprint(), bothFinding.evidenceFingerprint())
    }

    @Test
    fun aLapsedConditionReturnsAsTheSameFindingAndAnEarlierMarkStillApplies() {
        val app = entry(
            AppSecurityTestData.app(
                packageName = "test.app.both",
                granted = setOf(MICROPHONE),
                specialAccess = AppSecurityTestData.access(ACCESSIBILITY),
            ),
            SIDELOADED,
        )
        val r02 = app.findings.single()
        fun scan(counting: Int) = run(listOf(app), history(mapOf("test.app.both" to days(counting)))).apps.single()

        val before = scan(5).findings
        val lapsed = scan(N - 1).findings
        val returned = scan(7).findings

        assertEquals("lapsed: C-02 disappears, R-02 is back to itself", listOf(r02), lapsed)
        assertEquals(before.map { it.id }, returned.map { it.id })
        assertEquals(before.map { it.evidenceFingerprint() }, returned.map { it.evidenceFingerprint() })
        val marks = before.map {
            FindingMark(it.id, MarkStatus.DISMISSED, AppSecurityTestData.SIGNER, it.evidenceFingerprint(), DAY)
        }
        val applied = applyMarks(returned.map { SignedFinding(it, AppSecurityTestData.SIGNER) }, marks)
        assertTrue("the earlier marks apply", applied.findings.all { it.status == FindingStatus.DISMISSED })
        assertTrue(applied.staleMarkIds.isEmpty())
    }

    // ---- helpers

    private fun run(apps: List<AppFindings>, history: BackgroundHistory): CorrelationOutcome =
        DetectionRules.correlation.evaluate(apps, history, at)

    private fun entry(app: InstalledApp, category: InstallSourceCategory): AppFindings {
        val source = InstallSource(category, null)
        return AppFindings(app, source, DetectionRules.app.check(app, source, at).findings)
    }

    private fun mic(
        name: String,
        category: InstallSourceCategory = SIDELOADED,
        preinstalled: Boolean = false,
        sharedUid: Boolean = false,
    ) = entry(
        AppSecurityTestData.app(
            packageName = name,
            preinstalled = preinstalled,
            granted = setOf(MICROPHONE),
            sharedUid = sharedUid,
        ),
        category,
    )

    private fun accessibility(name: String, category: InstallSourceCategory = SIDELOADED, sharedUid: Boolean = false) =
        entry(
            AppSecurityTestData.app(
                packageName = name,
                specialAccess = AppSecurityTestData.access(SpecialAccess.ACCESSIBILITY),
                sharedUid = sharedUid,
            ),
            category,
        )

    private fun CorrelationOutcome.c02(): List<Finding> = apps.flatMap { it.findings }.filter { it.ruleId == "C-02" }

    private fun CorrelationOutcome.escalated(): List<Finding> =
        apps.flatMap { it.findings }.filter { it.explanation.whatChanged != null }

    private fun Finding.args() = explanation.summary.args

    private fun row(name: String, day: LocalDate, sent: Long) =
        DailyAppUsage(day, AppKey.Package(name), WIFI, ZERO, bytes(sent))

    private fun bytes(sent: Long) = ByteCounts(downloadBytes = 0, uploadBytes = sent)

    private companion object {
        const val HALF_DAY = 43_200L
        val DAY: LocalDate = LocalDate.of(2026, 10, 12)
        const val MICROPHONE = "android.permission.RECORD_AUDIO"
        const val CAMERA = "android.permission.CAMERA"
        val SIDELOADED = InstallSourceCategory.SIDELOADED
        val ACCESSIBILITY = SpecialAccess.ACCESSIBILITY
        val PERMISSION = EvidenceKind.PERMISSION_GRANTED
        val WIFI = UsageNetwork.WIFI
        val MOBILE = UsageNetwork.MOBILE
        val ZERO = ByteCounts.ZERO
        val ARGS_FOUR = mapOf("thresholdBytes" to "$T", "minDays" to "$N", "days" to "4")
        val ARGS_FIVE = mapOf("thresholdBytes" to "$T", "minDays" to "$N", "days" to "5")
    }
}
