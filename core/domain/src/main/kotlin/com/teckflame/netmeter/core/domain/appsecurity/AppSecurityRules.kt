package com.teckflame.netmeter.core.domain.appsecurity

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
 * One app-security rule (FR-APPSEC-003, V0.5 Plan §4.2, rule-set version [AppSecurityRules.VERSION]). Rules are
 * deterministic and read only the [InstalledApp] and its [InstallSource]. Every V0.5 rule uses level-1
 * (capability) evidence, so nothing above Suspicious is possible, and only R-01 reaches Suspicious.
 */
interface AppSecurityRule {
    val id: String

    /** The finding this rule makes about [app], or null if it does not apply. */
    fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding?
}

/** The V0.5 rule set, R-01..R-09 (OD-044). Explanations are text keys only; the feature modules hold the words. */
object AppSecurityRules {
    const val VERSION = 1

    /** Apps built for an Android version below this target SDK are reported (R-06): Android 10 is API 29. */
    const val OLD_TARGET_SDK_BELOW = 29

    val all: List<AppSecurityRule> = listOf(R01, R02, R03, R04, R05, R06, R07, R08, R09)

    /** Every finding the rule set makes about [app]. */
    fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): List<Finding> =
        all.mapNotNull { it.evaluate(app, source, scannedAt) }

    /** [Finding.create] with this rule set's version; tests use it to check that the model refuses a finding. */
    @Suppress("LongParameterList") // One parameter per field of a finding a rule decides; named at every call.
    internal fun create(
        rule: String,
        app: InstalledApp,
        classification: Classification,
        evidence: List<EvidenceItem>,
        text: Explanation,
        at: Instant,
    ): FindingResult = Finding.create(
        ruleId = rule,
        ruleVersion = VERSION,
        subject = Subject.App(app.packageName),
        classification = classification,
        evidence = evidence,
        explanation = text,
        seenAt = at,
    )
}
