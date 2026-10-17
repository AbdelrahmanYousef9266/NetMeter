package com.teckflame.netmeter.core.detection.snapshot

import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures
import com.teckflame.netmeter.core.detection.baseline.BaselineFixtures.MB
import com.teckflame.netmeter.core.detection.baseline.BaselineRuleSet
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * V0.9 step 5 (TC-V09-006, RISK-056 method): a behaviour snapshot of every B-01 outcome on fixed synthetic inputs, in
 * its **own** record, separate from `rule-outputs.txt` and `correlation-outputs.txt` (both stay byte-identical). A
 * later change to B-01 or its values (k, the minimum day, the floor, persistence, learning) must show up here as a
 * diff.
 *
 * Inputs: 16 apps (pre-installed or not × shared user ID or not × no other finding, a C-02 finding, an R-02 finding
 * escalated by C-01, or a plain R-02 finding; package names `test.base.*`) under thirteen histories and coverages (no
 * Usage Access, unreadable, steady, at, below, and above the threshold, one unusual day, step change, silent then
 * 10 MB, learning, missing days outside the copied range, nothing covered, a reset anchor). One line per history
 * (status, counts, rejections) and one per finding: the input's label, rule id, version, subject, finding id,
 * classification, evidence level, evidence fingerprint, explanation keys with their arguments (sorted), and actions.
 * Lines sorted, LF-separated.
 *
 * **Recording** (only to create or deliberately update this record, never in CI, never together with another
 * snapshot): `./gradlew :core:detection:test --tests "*BaselineOutputSnapshotTest"
 * "-Pnetmeter.recordBaselineSnapshot=true"`; refused when the `CI` environment variable is set.
 */
class BaselineOutputSnapshotTest {
    @Test
    fun baselineOutputsMatchTheRecordedSnapshot() {
        val lines = snapshotLines()
        assertTrue("B-01 occurs", lines.any { "rule=B-01" in it })
        assertTrue("suppression occurs", lines.any { "suppressed=" in it && "suppressed=0" !in it })

        if (System.getProperty(RECORD_PROPERTY) == "true") {
            check(System.getenv("CI").isNullOrBlank()) { "The baseline snapshot is never recorded in CI" }
            File(RECORD_PATH).apply { parentFile.mkdirs() }.writeText(lines.joinToString("\n", postfix = "\n"))
            return
        }

        val stream = javaClass.getResourceAsStream("/$RECORD")
            ?: return fail("Missing $RECORD: record it once with -P$RECORD_PROPERTY=true (see the KDoc)")
        val recorded = stream.bufferedReader().use { it.readText() }.replace("\r\n", "\n").trimEnd('\n').split('\n')
        val firstDifference = (0 until maxOf(recorded.size, lines.size))
            .firstOrNull { recorded.getOrNull(it) != lines.getOrNull(it) }
        if (firstDifference != null) {
            fail(
                "Baseline outputs differ from $RECORD at line ${firstDifference + 1} " +
                    "(recorded ${recorded.size} lines, now ${lines.size}):\n" +
                    "  recorded: ${recorded.getOrNull(firstDifference) ?: "<none>"}\n" +
                    "  now:      ${lines.getOrNull(firstDifference) ?: "<none>"}",
            )
        }
        assertEquals(recorded.size, lines.size)
    }

    private fun snapshotLines(): List<String> {
        val fixtures = appFixtures()
        val apps = fixtures.map { it.second }
        val names = apps.map { it.app.packageName }
        return cases(names).flatMap { case ->
            val outcome = BaselineRuleSet.evaluate(apps, case.history, case.covered, BaselineFixtures.at, case.anchors)
            val header = listOf(
                "history=${case.name}",
                "status=${outcome.status}",
                "evaluated=${outcome.evaluated}",
                "learning=${outcome.learning}",
                "suppressed=${outcome.suppressedByCorrelation}",
                "rejected=${outcome.rejected}",
            ).joinToString(SEPARATOR)
            val labels = fixtures.associate { (label, entry) -> Subject.App(entry.app.packageName).key to label }
            listOf(header) + outcome.findings.map { line("${case.name} ${labels.getValue(it.subject.key)}", it) }
        }.sorted()
    }

    /** 2 × 2 × 4 = 16 apps. */
    private fun appFixtures(): List<Pair<String, AppFindings>> {
        var index = 0
        val fixtures = mutableListOf<Pair<String, AppFindings>>()
        for (preinstalled in BOOLEANS) {
            for (sharedUid in BOOLEANS) {
                for (other in OTHER_FINDINGS) {
                    val name = "test.base.%03d".format(index++)
                    val findings = when (other) {
                        "none" -> emptyList()
                        "C-01" -> listOf(BaselineFixtures.escalatedR02(name))
                        else -> listOf(BaselineFixtures.otherFinding(other, name))
                    }
                    val label = "pre=$preinstalled sharedUid=$sharedUid other=$other"
                    fixtures += label to BaselineFixtures.entry(name, preinstalled, sharedUid, findings)
                }
            }
        }
        return fixtures
    }

    private class Case(
        val name: String,
        val history: BaselineHistory,
        val covered: CoveredRange = BaselineFixtures.allCovered,
        val anchors: Map<String, Long> = emptyMap(),
    )

    /** Every app gets the same per-day pattern (index 30 = the evaluation day). */
    private fun cases(names: List<String>): List<Case> {
        fun all(overrides: Map<Int, Long?>, quiet: Long = 2 * MB) =
            BaselineFixtures.history(names.flatMap { BaselineFixtures.steady(it, quiet, overrides) })
        val last2 = { x: Long -> mapOf(29 to x, 30 to x) }
        val silent = (1..28).associateWith { null } + mapOf(0 to 0L, 29 to 10 * MB, 30 to 10 * MB)
        val from = BaselineFixtures.from
        return listOf(
            Case("noUsageAccess", BaselineHistory.NoUsageAccess),
            Case("unreadable", BaselineHistory.Unreadable),
            Case("steady", all(emptyMap())),
            Case("belowThreshold", all(last2(8 * MB - 1))),
            Case("atThreshold", all(last2(8 * MB))),
            Case("aboveThreshold", all(last2(60 * MB))),
            Case("oneUnusualDay", all(mapOf(30 to 60 * MB))),
            Case("stepChange", all(mapOf(28 to 30 * MB, 29 to 30 * MB, 30 to 30 * MB), quiet = 3 * MB)),
            Case("silentThen10MB", all(silent, quiet = 0L)),
            Case("learning13Days", all((0..16).associateWith { null } + last2(60 * MB))),
            Case("missingOutsideCopiedRange", all(silent, quiet = 0L), CoveredRange(from + 21, from + 30, from)),
            Case("nothingCovered", all(last2(60 * MB)), CoveredRange.NOTHING),
            Case("resetAnchor", all(last2(60 * MB)), anchors = names.associateWith { from + 20 }),
        )
    }

    private fun line(input: String, finding: Finding): String {
        val text = finding.explanation
        return listOf(
            "input=$input",
            "rule=${finding.ruleId}",
            "version=${finding.ruleVersion}",
            "subject=${finding.subject.key}",
            "id=${finding.id}",
            "classification=${finding.classification}",
            "level=${finding.evidenceLevel}",
            "fingerprint=${finding.evidenceFingerprint()}",
            "summary=${text.summary.render()}",
            "why=${text.whyClassified.render()}",
            "doesNotProve=${text.whatThisDoesNotProve?.render() ?: "-"}",
            "whatChanged=${text.whatChanged?.render() ?: "-"}",
            "actions=${text.recommendedActions.joinToString(",")}",
        ).joinToString(SEPARATOR)
    }

    private fun TextKey.render(): String =
        key + args.toSortedMap().entries.joinToString(",", prefix = "{", postfix = "}") { "${it.key}=${it.value}" }

    private companion object {
        const val RECORD = "snapshot/baseline-outputs.txt"
        const val RECORD_PATH = "src/test/resources/$RECORD"
        const val RECORD_PROPERTY = "netmeter.recordBaselineSnapshot"
        const val SEPARATOR = " | "

        val BOOLEANS = listOf(false, true)
        val OTHER_FINDINGS = listOf("none", "C-02", "C-01", "R-02")
    }
}
