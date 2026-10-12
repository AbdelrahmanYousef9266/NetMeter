package com.teckflame.netmeter.core.detection.appsecurity

import com.teckflame.netmeter.core.detection.DetectionRule
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.Subject
import java.time.Instant

/**
 * One app-security rule (FR-APPSEC-003, V0.5 Plan §4.2), with its own id and version ([DetectionRule], V0.7). Rules are
 * deterministic and read only the [InstalledApp] and its [InstallSource]. Every V0.5 rule uses level-1
 * (capability) evidence, so nothing above Suspicious is possible, and only R-01 reaches Suspicious.
 */
interface AppSecurityRule : DetectionRule {

    /** The finding this rule makes about [app], or null if it does not apply. */
    fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding?
}

/** The V0.5 rule set, R-01..R-09 (OD-044). Explanations are text keys only; the feature modules hold the words. */
object AppSecurityRules {
    /**
     * Apps built for an Android version below this target SDK are reported (R-06): API 23 is Android 6, the
     * runtime-permission boundary; an app built for an earlier version gets every permission it asks for when it is
     * installed. Was 29 (Android 10) until 2026-10-10: the false-positive review found 9 of 17 findings on the
     * reference phone from R-06, most for target SDK 28 (reviewer decision, V0.5 Plan §4.4, OD-055).
     */
    const val OLD_TARGET_SDK_BELOW = 23

    val all: List<AppSecurityRule> = listOf(R01, R02, R03, R04, R05, R06, R07, R08, R09)

    /** Every finding the rule set makes about [app]. */
    fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): List<Finding> =
        all.mapNotNull { it.evaluate(app, source, scannedAt) }

    /** [Finding.create] with [rule]'s id and version; tests use it to check that the model refuses a finding. */
    @Suppress("LongParameterList") // One parameter per field of a finding a rule decides; named at every call.
    internal fun create(
        rule: AppSecurityRule,
        app: InstalledApp,
        classification: Classification,
        evidence: List<EvidenceItem>,
        text: Explanation,
        at: Instant,
    ): FindingResult = Finding.create(
        ruleId = rule.id,
        ruleVersion = rule.version,
        subject = Subject.App(app.packageName),
        classification = classification,
        evidence = evidence,
        explanation = text,
        seenAt = at,
    )
}
