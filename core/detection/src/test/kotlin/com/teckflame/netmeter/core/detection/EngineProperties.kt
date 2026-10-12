package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.ObservationWindow
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import java.time.Instant
import kotlin.random.Random

/**
 * Seeded property tests without a library (V0.7 Plan §12, OD-076): [SEEDS] × [CASES] generated cases each, the same
 * cases on every run. A failing case is reported with its seed and case number, so it can be replayed.
 */
internal object EngineProperties {
    val SEEDS = listOf(7L, 2_026L, 1_010L)
    const val CASES = 500

    val start: Instant = AppSecurityTestData.scanTime

    /** Runs [body] for every seed and case; an assertion failure names the property, seed, and case. */
    fun forAll(property: String, body: (random: Random, case: Int) -> Unit) {
        for (seed in SEEDS) {
            val random = Random(seed)
            for (case in 0 until CASES) {
                try {
                    body(random, case)
                } catch (failure: AssertionError) {
                    throw AssertionError("$property failed at seed=$seed case=$case: ${failure.message}", failure)
                }
            }
        }
    }

    /** A random app for the real rules: every input the rules read is drawn. Synthetic package names only. */
    fun app(random: Random, case: Int): Pair<InstalledApp, InstallSource> {
        val access = SpecialAccess.entries.associateWith { AccessState.entries.random(random) }
        val app = AppSecurityTestData.app(
            packageName = "test.app.p%04d".format(case),
            preinstalled = random.nextInt(4) == 0,
            installer = AppSecurityTestData.noInstaller,
            targetSdk = listOf(1, 21, 22, 23, 28, 35, 36).random(random),
            debuggable = random.nextInt(5) == 0,
            specialAccess = access,
            monitoringTool = listOf(null, null, null, "", "child_monitoring", "other_value").random(random),
        )
        return app to InstallSource(InstallSourceCategory.entries.random(random), null)
    }

    private val kinds = EvidenceKind.entries
    private val sources = EvidenceSource.entries

    /** A random evidence item at [level] (levels 1-3; level 4 has no admissible source). */
    fun item(random: Random, level: EvidenceLevel = EvidenceLevel.CAPABILITY): EvidenceItem = EvidenceItem(
        kind = kinds.random(random),
        level = level,
        source = sources.random(random),
        window = ObservationWindow.at(start),
        detail = mapOf("value" to "v${random.nextInt(6)}"),
    )

    fun explanation(whatChanged: Boolean): Explanation = Explanation(
        summary = TextKey("test_rule_summary", mapOf("n" to "1")),
        whyClassified = TextKey("test_why"),
        whatThisDoesNotProve = TextKey("test_does_not_prove"),
        recommendedActions = listOf(UserAction.APP_INFO),
        whatChanged = if (whatChanged) TextKey("test_what_changed", mapOf("from" to "INFORMATIONAL")) else null,
    )

    /**
     * A valid level-1 finding of rule [ruleId] about one of a few subjects (so ids repeat): Informational with one or
     * two items, or Suspicious with two (invariant 3 at level 1).
     */
    fun finding(random: Random, ruleId: String = "T-0${random.nextInt(1, 4)}"): Finding {
        val suspicious = random.nextBoolean()
        val evidence = if (suspicious) {
            listOf(item(random).copy(detail = mapOf("value" to "a")), item(random).copy(detail = mapOf("value" to "b")))
        } else {
            List(random.nextInt(1, 3)) { item(random) }.distinct()
        }
        val result = Finding.create(
            ruleId = ruleId,
            ruleVersion = 1,
            subject = Subject.App("test.app.s${random.nextInt(3)}"),
            classification = if (suspicious) Classification.SUSPICIOUS else Classification.INFORMATIONAL,
            evidence = evidence,
            explanation = explanation(whatChanged = false),
            seenAt = start.plusSeconds(random.nextLong(0, 86_400)),
        )
        return (result as FindingResult.Created).finding
    }

    /** Every explanation key is a key, never text (FR-DETECT-007): lower case, digits, underscores. */
    val KEY = Regex("^[a-z0-9_]+$")
}
