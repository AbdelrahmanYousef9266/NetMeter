package com.teckflame.netmeter.core.detection.snapshot

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.evidenceFingerprint
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * TC-V07-001 part 1 (V0.7 Plan §1.4, §13 step 2; RISK-056, OD-066): a behaviour snapshot of every output of rules
 * R-01..R-09 and NS-01..NS-04 on fixed synthetic test data, taken on the code **before** the rules move to
 * `:core:detection`. After the move the same test, moved with the rules, must reproduce [RECORD] byte for byte: the
 * same findings, finding ids, and evidence fingerprints, so no stored mark (OD-046) stops applying. Since V0.7 step 7
 * the rules are evaluated through the engine route the app uses (`DetectionRules`: deduplication and the V0.7
 * ceiling), so the record also proves that the engine changes no existing output.
 *
 * One line per finding: the input's label, rule id, rule version, subject key, finding id, classification, evidence
 * level, `evidenceFingerprint()`, and every explanation key with its arguments (sorted) and the user actions. Lines
 * are sorted, LF-separated; a CRLF working copy (Windows checkout) is normalised when read.
 *
 * Fixtures are synthetic only (package names `test.app.*`, installers `test.installer.*`, the fixed signer of
 * `AppSecurityTestData`); nothing from a phone. Apps: (A) every combination of pre-installed, install-source
 * category, and the four special accesses rules read; (B) every special access in every [AccessState]; (C) target
 * SDK bands around the R-06 boundary; (D) debuggable; (E) monitoring-tool values. Network: all 1,440 snapshots of
 * `NetworkSecurityTestData.allSnapshots`.
 *
 * **Recording** (only to create or deliberately update the record, never in CI):
 * `./gradlew :core:domain:test --tests "*RuleOutputSnapshotTest" "-Pnetmeter.recordSnapshot=true"` (quoted, so
 * PowerShell keeps the property whole). The property is
 * passed to the test JVM by `core/domain/build.gradle.kts`; recording refuses to run when the `CI` environment
 * variable is set. Without the property the test only compares, and fails with the first differing line.
 */
class RuleOutputSnapshotTest {
    @Test
    fun ruleOutputsMatchTheRecordedSnapshot() {
        val lines = snapshotLines()
        assertTrue("the snapshot must not be empty", lines.isNotEmpty())
        val ruleIds = lines.map { it.substringAfter("rule=").substringBefore(SEPARATOR) }.toSet()
        assertEquals("every rule fires at least once on the fixtures", ALL_RULE_IDS, ruleIds)

        if (System.getProperty(RECORD_PROPERTY) == "true") {
            check(System.getenv("CI").isNullOrBlank()) { "The rule snapshot is never recorded in CI" }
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
                "Rule outputs differ from $RECORD at line ${firstDifference + 1} " +
                    "(recorded ${recorded.size} lines, now ${lines.size}):\n" +
                    "  recorded: ${recorded.getOrNull(firstDifference) ?: "<none>"}\n" +
                    "  now:      ${lines.getOrNull(firstDifference) ?: "<none>"}",
            )
        }
    }

    /** Every finding of every fixture, one sorted line each. */
    private fun snapshotLines(): List<String> {
        val appLines = appFixtures().flatMap { (label, app, source) ->
            DetectionRules.app.evaluate(app, source, AppSecurityTestData.scanTime).map { line(label, it) }
        }
        val networkLines = NetworkSecurityTestData.allSnapshots.flatMap { snapshot ->
            DetectionRules.network.evaluate(snapshot, AppSecurityTestData.scanTime).map { line(label(snapshot), it) }
        }
        return (appLines + networkLines).sorted()
    }

    private data class AppFixture(val label: String, val app: InstalledApp, val source: InstallSource)

    /** The app fixtures (sets A–E of the KDoc), in a fixed order; each gets its own synthetic package name. */
    private fun appFixtures(): List<AppFixture> {
        val specs = mutableListOf<Spec>()
        // A: pre-installed x install-source category x the four special accesses the rules read.
        for (preinstalled in BOOLEANS) {
            for (category in InstallSourceCategory.entries) {
                for (mask in 0 until (1 shl RULE_ACCESSES.size)) {
                    val on = RULE_ACCESSES.filterIndexed { bit, _ -> mask and (1 shl bit) != 0 }
                    specs += Spec("A", preinstalled, category, states = on.associateWith { AccessState.ON })
                }
            }
        }
        // B: every special access in every state, alone.
        for (access in SpecialAccess.entries) {
            for (state in AccessState.entries) {
                for (preinstalled in BOOLEANS) {
                    for (category in listOf(InstallSourceCategory.SIDELOADED, InstallSourceCategory.APP_STORE)) {
                        specs += Spec("B", preinstalled, category, states = mapOf(access to state))
                    }
                }
            }
        }
        // C, D, E: target SDK bands, debuggable, monitoring-tool values.
        for (preinstalled in BOOLEANS) {
            TARGET_SDKS.forEach { specs += Spec("C", preinstalled, targetSdk = it) }
            BOOLEANS.forEach { specs += Spec("D", preinstalled, debuggable = it) }
            MONITORING_VALUES.forEach { specs += Spec("E", preinstalled, monitoring = it) }
        }
        return specs.mapIndexed { index, spec -> spec.fixture("test.app.%03d".format(index)) }
    }

    /** One app fixture's inputs. Accesses not in [states] are OFF. */
    private data class Spec(
        val set: String,
        val preinstalled: Boolean,
        val category: InstallSourceCategory = InstallSourceCategory.APP_STORE,
        val states: Map<SpecialAccess, AccessState> = emptyMap(),
        val targetSdk: Int = DEFAULT_TARGET_SDK,
        val debuggable: Boolean = false,
        val monitoring: String? = null,
    ) {
        fun fixture(packageName: String): AppFixture {
            val access = SpecialAccess.entries.associateWith { states[it] ?: AccessState.OFF }
            val app = AppSecurityTestData.app(
                packageName = packageName,
                preinstalled = preinstalled,
                installer = AppSecurityTestData.noInstaller,
                targetSdk = targetSdk,
                debuggable = debuggable,
                specialAccess = access,
                monitoringTool = monitoring,
            )
            val accessLabel = states.entries.joinToString("+") { "${it.key}:${it.value}" }.ifEmpty { "-" }
            val label = "$set pre=$preinstalled source=$category access=$accessLabel sdk=$targetSdk " +
                "debuggable=$debuggable monitoring=${monitoring?.let { "'$it'" } ?: "-"}"
            return AppFixture(label, app, InstallSource(category, INSTALLERS[category]))
        }
    }

    private fun label(snapshot: NetworkSecuritySnapshot): String {
        val type = when (val fact = snapshot.securityType) {
            is Fact.Known -> fact.value.name
            is Fact.Unavailable -> "unavailable:${fact.reason}"
        }
        return "network transport=${snapshot.transport} type=$type validated=${snapshot.validated} " +
            "captive=${snapshot.captivePortal} privateDns=${snapshot.privateDns} proxy=${snapshot.proxySet}"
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
            "actions=${text.recommendedActions.joinToString(",")}",
        ).joinToString(SEPARATOR)
    }

    private fun TextKey.render(): String =
        key + args.toSortedMap().entries.joinToString(",", prefix = "{", postfix = "}") { "${it.key}=${it.value}" }

    private companion object {
        const val RECORD = "snapshot/rule-outputs.txt"
        const val RECORD_PATH = "src/test/resources/$RECORD"
        const val RECORD_PROPERTY = "netmeter.recordSnapshot"
        const val SEPARATOR = " | "
        const val DEFAULT_TARGET_SDK = 35

        val BOOLEANS = listOf(false, true)

        /** The special accesses the rules read; the others are covered alone in set B. */
        val RULE_ACCESSES = listOf(
            SpecialAccess.ACCESSIBILITY,
            SpecialAccess.NOTIFICATION_ACCESS,
            SpecialAccess.DEVICE_ADMIN,
            SpecialAccess.INSTALL_UNKNOWN_APPS,
        )

        /** Around R-06's boundary (target SDK below 23) and up to the current target. */
        val TARGET_SDKS = listOf(1, 21, 22, 23, 24, 28, 29, 35, 36)

        /** Play's documented values, a third value, blank, and absent (R-09). */
        val MONITORING_VALUES = listOf(null, "", " ", "child_monitoring", "enterprise_management", "other_value")

        /** Synthetic installers; a category without an installer has none. */
        val INSTALLERS = mapOf(
            InstallSourceCategory.APP_STORE to "test.installer.store",
            InstallSourceCategory.PREINSTALLED_OR_OEM to "test.installer.oem",
            InstallSourceCategory.WEB_APP to "test.installer.browser",
            InstallSourceCategory.SIDELOADED to "test.installer.files",
        )

        val ALL_RULE_IDS = setOf(
            "R-01", "R-02", "R-03", "R-04", "R-05", "R-06", "R-07", "R-08", "R-09",
            "NS-01", "NS-02", "NS-03", "NS-04",
        )
    }
}
