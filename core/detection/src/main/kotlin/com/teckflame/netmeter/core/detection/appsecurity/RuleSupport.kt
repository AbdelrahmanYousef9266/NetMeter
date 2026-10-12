package com.teckflame.netmeter.core.detection.appsecurity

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
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import java.time.Instant

internal const val WHY_CAPABILITY = "appsec_why_capability"
internal const val WHY_COMBINATION = "appsec_why_capability_combination"
private const val DOES_NOT_PROVE = "appsec_does_not_prove"

/**
 * Builds a rule's finding through [Finding.create] only. A rejection means the rule itself is wrong (the rule tests
 * cover every input combination), so it fails loudly instead of hiding a finding.
 */
@Suppress("LongParameterList") // One parameter per field of a finding a rule decides; named at every call.
internal fun ruleFinding(
    rule: AppSecurityRule,
    app: InstalledApp,
    classification: Classification,
    evidence: List<EvidenceItem>,
    text: Explanation,
    at: Instant,
): Finding = when (val result = AppSecurityRules.create(rule.id, app, classification, evidence, text, at)) {
    is FindingResult.Created -> result.finding
    is FindingResult.Rejected -> error("Rule ${rule.id} broke a Finding invariant: ${result.violation}")
}

/** An Informational finding (every rule except R-01). */
internal fun informational(
    rule: AppSecurityRule,
    app: InstalledApp,
    evidence: List<EvidenceItem>,
    text: Explanation,
    at: Instant,
): Finding = ruleFinding(rule, app, Classification.INFORMATIONAL, evidence, text, at)

/** The explanation of a rule, in text keys: `appsec_<rule>_summary` with the app's package name and [extra]. */
internal fun explanation(
    rule: AppSecurityRule,
    app: InstalledApp,
    why: String,
    actions: List<UserAction>,
    vararg extra: Pair<String, String>,
) = Explanation(
    summary = TextKey(
        key = "appsec_${rule.id.lowercase().replace("-", "")}_summary",
        args = mapOf("app" to app.packageName) + extra,
    ),
    whyClassified = TextKey(why),
    whatThisDoesNotProve = TextKey(DOES_NOT_PROVE, mapOf("app" to app.packageName)),
    recommendedActions = actions,
)

/** R-01's trigger; R-02, R-04, and R-05 use it so that the same access is not reported twice. */
internal fun InstalledApp.isHighRiskCombination(source: InstallSource): Boolean = !preinstalled &&
    source.category == InstallSourceCategory.SIDELOADED &&
    isOn(SpecialAccess.ACCESSIBILITY) &&
    (isOn(SpecialAccess.NOTIFICATION_ACCESS) || isOn(SpecialAccess.DEVICE_ADMIN))

/** The level-1 evidence items an app can give; an access item is null when the access is not turned on. */
internal class AppEvidence(private val app: InstalledApp, private val source: InstallSource, at: Instant) {
    private val window = ObservationWindow.at(at)

    private fun access(access: SpecialAccess, from: EvidenceSource) = if (app.isOn(access)) {
        capability(EvidenceKind.SPECIAL_ACCESS_ENABLED, from, "access" to access.name)
    } else {
        null
    }

    private fun capability(kind: EvidenceKind, from: EvidenceSource, vararg detail: Pair<String, String>) =
        EvidenceItem(kind, EvidenceLevel.CAPABILITY, from, window, mapOf(*detail))

    val accessibility = access(SpecialAccess.ACCESSIBILITY, EvidenceSource.ACCESSIBILITY_SETTING)
    val notificationAccess = access(SpecialAccess.NOTIFICATION_ACCESS, EvidenceSource.NOTIFICATION_LISTENER_SETTING)
    val deviceAdmin = access(SpecialAccess.DEVICE_ADMIN, EvidenceSource.DEVICE_POLICY)
    val installUnknownApps = access(SpecialAccess.INSTALL_UNKNOWN_APPS, EvidenceSource.APP_OPS)
    val installSource: EvidenceItem
        get() = capability(
            EvidenceKind.INSTALL_SOURCE,
            EvidenceSource.PACKAGE_MANAGER,
            "category" to source.category.name,
            "installer" to (source.installerPackage ?: ""),
        )
    val targetSdk: EvidenceItem
        get() = capability(EvidenceKind.TARGET_SDK, EvidenceSource.PACKAGE_MANAGER, "targetSdk" to "${app.targetSdk}")
    val debuggable: EvidenceItem
        get() = capability(EvidenceKind.DEBUGGABLE, EvidenceSource.PACKAGE_MANAGER, "debuggable" to "true")
    val monitoringTool: EvidenceItem?
        get() = app.monitoringTool?.let {
            capability(EvidenceKind.MONITORING_TOOL_DECLARED, EvidenceSource.PACKAGE_MANAGER, "value" to it)
        }
}
