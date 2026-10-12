package com.teckflame.netmeter.core.detection.snapshot

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData
import com.teckflame.netmeter.core.testing.correlation.CorrelationTestData.T
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * V0.7 step 8 (TC-V07-006, RISK-056 for the new rules): a behaviour snapshot of every C-01 and C-02 outcome on fixed
 * synthetic inputs, in its **own** record, separate from `RuleOutputSnapshotTest`'s (which stays byte-identical and
 * covers R-01..R-09 and NS-01..NS-04 only). A later change to the C-rules must show up here as a diff.
 *
 * Inputs: 168 apps (pre-installed or not × every install-source category × seven capability sets × shared user ID or
 * not; package names `test.corr.*`) under ten histories (no Usage Access, unreadable, no stored day, 2 stored days,
 * and six stored-day patterns around T and N, with and without a gap). One line per history (status, stored days,
 * shared-UID exclusions) and one per finding that the correlation created or changed: the input's label, rule id,
 * version, subject, finding id, classification, evidence level, evidence fingerprint, explanation keys with their
 * arguments (sorted), and actions. Lines sorted, LF-separated.
 *
 * **Recording** (only to create or deliberately update this record, never in CI, never together with the other
 * snapshot): `./gradlew :core:detection:test --tests "*CorrelationOutputSnapshotTest"
 * "-Pnetmeter.recordCorrelationSnapshot=true"`; refused when the `CI` environment variable is set.
 */
class CorrelationOutputSnapshotTest {
    @Test
    fun correlationOutputsMatchTheRecordedSnapshot() {
        val lines = snapshotLines()
        val rules = lines.map { it.substringAfter("rule=", "-").substringBefore(SEPARATOR) }.toSet()
        assertTrue("C-01 and C-02 both occur", rules.containsAll(setOf("C-02", "R-02")))
        assertTrue("C-01 escalates", lines.any { "whatChanged=corr_c01_what_changed" in it })

        if (System.getProperty(RECORD_PROPERTY) == "true") {
            check(System.getenv("CI").isNullOrBlank()) { "The correlation snapshot is never recorded in CI" }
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
                "Correlation outputs differ from $RECORD at line ${firstDifference + 1} " +
                    "(recorded ${recorded.size} lines, now ${lines.size}):\n" +
                    "  recorded: ${recorded.getOrNull(firstDifference) ?: "<none>"}\n" +
                    "  now:      ${lines.getOrNull(firstDifference) ?: "<none>"}",
            )
        }
        assertEquals(recorded.size, lines.size)
    }

    private fun snapshotLines(): List<String> {
        val fixtures = appFixtures()
        val entries = fixtures.map { it.second }
        return histories(entries.map { it.app.packageName }).flatMap { (name, history) ->
            val outcome = DetectionRules.correlation.evaluate(entries, history, AT)
            val header = listOf(
                "history=$name",
                "status=${outcome.status}",
                "stored=${outcome.storedDays}",
                "sharedUidExcluded=${outcome.sharedUidExcluded}",
                "rejected=${outcome.rejected}",
            ).joinToString(SEPARATOR)
            val changed = fixtures.zip(outcome.apps).flatMap { (fixture, after) ->
                after.findings.filter { it !in fixture.second.findings }.map { line("$name ${fixture.first}", it) }
            }
            listOf(header) + changed
        }.sorted()
    }

    /** 2 × 6 × 7 × 2 = 168 apps, each with its R-rule findings. */
    private fun appFixtures(): List<Pair<String, AppFindings>> {
        var index = 0
        val fixtures = mutableListOf<Pair<String, AppFindings>>()
        for (preinstalled in BOOLEANS) {
            for (category in InstallSourceCategory.entries) {
                for ((capability, granted, access) in CAPABILITIES) {
                    for (sharedUid in BOOLEANS) {
                        val app = AppSecurityTestData.app(
                            packageName = "test.corr.%03d".format(index++),
                            preinstalled = preinstalled,
                            installer = AppSecurityTestData.noInstaller,
                            granted = granted,
                            specialAccess = AppSecurityTestData.access(*access.toTypedArray()),
                            sharedUid = sharedUid,
                        )
                        val source = InstallSource(category, null)
                        val findings = DetectionRules.app.check(app, source, AT).findings
                        val label = "pre=$preinstalled source=$category capability=$capability sharedUid=$sharedUid"
                        fixtures += label to AppFindings(app, source, findings)
                    }
                }
            }
        }
        return fixtures
    }

    /** The ten histories; every app gets the same per-day pattern. */
    private fun histories(packages: List<String>): List<Pair<String, BackgroundHistory>> {
        fun all(days: List<Long?>, gaps: Set<Int> = emptySet()) =
            CorrelationTestData.history(packages.associateWith { days }, gaps)
        return listOf(
            "noUsageAccess" to BackgroundHistory.NoUsageAccess,
            "unreadable" to BackgroundHistory.Unreadable,
            "noStoredDay" to all(CorrelationTestData.days(7), gaps = (0..6).toSet()),
            "twoStoredDays" to all(CorrelationTestData.days(7), gaps = (2..6).toSet()),
            "2daysAtT" to all(CorrelationTestData.days(2)),
            "3daysAtT" to all(CorrelationTestData.days(3)),
            "3daysBelowT" to all(CorrelationTestData.days(3, T - 1)),
            "3daysAtTOneGap" to all(CorrelationTestData.days(3), gaps = setOf(1)),
            "4daysAboveT" to all(CorrelationTestData.days(4, T * 3)),
            "7daysAtT" to all(CorrelationTestData.days(7)),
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

    private data class Capability(val name: String, val granted: Set<String>, val access: List<SpecialAccess>)

    private companion object {
        const val RECORD = "snapshot/correlation-outputs.txt"
        const val RECORD_PATH = "src/test/resources/$RECORD"
        const val RECORD_PROPERTY = "netmeter.recordCorrelationSnapshot"
        const val SEPARATOR = " | "
        const val MICROPHONE = "android.permission.RECORD_AUDIO"
        const val CAMERA = "android.permission.CAMERA"

        val AT = CorrelationTestData.window.end.plusSeconds(43_200)
        val BOOLEANS = listOf(false, true)
        val CAPABILITIES = listOf(
            Capability("none", emptySet(), emptyList()),
            Capability("microphone", setOf(MICROPHONE), emptyList()),
            Capability("camera", setOf(CAMERA), emptyList()),
            Capability("both", setOf(MICROPHONE, CAMERA), emptyList()),
            Capability("accessibility", emptySet(), listOf(SpecialAccess.ACCESSIBILITY)),
            Capability("accessibility+microphone", setOf(MICROPHONE), listOf(SpecialAccess.ACCESSIBILITY)),
            Capability(
                "accessibility+notifications",
                emptySet(),
                listOf(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
            ),
        )
    }
}
