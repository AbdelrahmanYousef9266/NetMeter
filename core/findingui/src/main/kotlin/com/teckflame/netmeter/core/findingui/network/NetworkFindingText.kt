package com.teckflame.netmeter.core.findingui.network

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.findingui.R
import java.time.Instant

/*
 * Network findings in words (UI-SCR-050, UI/UX spec §3e; OD-058, OD-064). Moved from `:feature:networksecurity`
 * (V0.7 step 10, OD-074) with identical text: the domain holds explanation keys; every word is a string resource of
 * this module. Pure functions, JVM-tested (golden record `networksecurity-finding-texts.txt`). Gate 14 reads this
 * file's literals too (keys, not text). Nothing here can show a network name, an address, or a host.
 */

/** One evidence item: [text] with an optional resource [argument], where it came from, and when. */
data class EvidenceLine(
    @param:StringRes val text: Int,
    @param:StringRes val argument: Int?,
    @param:StringRes val source: Int,
    val checkedAt: Instant,
)

/** One finding in words, in the V0.5 finding-detail order (UI-SCR-031); no mark or dismiss (OD-059). */
data class FindingItem(
    val ruleId: String,
    @param:StringRes val title: Int,
    @param:StringRes val label: Int,
    @param:StringRes val summary: Int,
    @param:StringRes val why: Int,
    val evidence: List<EvidenceLine>,
    @param:StringRes val doesNotShow: Int,
    val actions: List<UserAction>,
)

/** OD-064: PSK is "WPA/WPA2-Personal (password)", never "WPA2"; SAE "WPA3-Personal"; OWE "Enhanced Open". */
@StringRes
fun WifiSecurity.textRes(): Int = when (this) {
    WifiSecurity.OPEN -> R.string.feature_networksecurity_type_open
    WifiSecurity.ENHANCED_OPEN -> R.string.feature_networksecurity_type_enhanced_open
    WifiSecurity.WEP -> R.string.feature_networksecurity_type_wep
    WifiSecurity.WPA_PERSONAL -> R.string.feature_networksecurity_type_wpa_personal
    WifiSecurity.WPA3_PERSONAL -> R.string.feature_networksecurity_type_wpa3_personal
    WifiSecurity.WPA_ENTERPRISE -> R.string.feature_networksecurity_type_wpa_enterprise
    WifiSecurity.WPA3_ENTERPRISE -> R.string.feature_networksecurity_type_wpa3_enterprise
    WifiSecurity.WPA3_ENTERPRISE_192_BIT -> R.string.feature_networksecurity_type_wpa3_enterprise_192
    WifiSecurity.WAPI_PERSONAL -> R.string.feature_networksecurity_type_wapi_personal
    WifiSecurity.WAPI_ENTERPRISE -> R.string.feature_networksecurity_type_wapi_enterprise
    WifiSecurity.PASSPOINT -> R.string.feature_networksecurity_type_passpoint
    WifiSecurity.OSEN -> R.string.feature_networksecurity_type_osen
    WifiSecurity.DPP -> R.string.feature_networksecurity_type_dpp
}

/** A rule's title, summary, and what it doesn't show, by rule id (keys `netsec_<rule>_*`, plan §4). */
private class RuleText(
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    @param:StringRes val doesNotShow: Int,
)

private val RULE_TEXT = mapOf(
    "netsec_ns01" to RuleText(
        R.string.feature_networksecurity_ns01_title,
        R.string.feature_networksecurity_ns01_summary,
        R.string.feature_networksecurity_ns01_does_not_prove,
    ),
    "netsec_ns02" to RuleText(
        R.string.feature_networksecurity_ns02_title,
        R.string.feature_networksecurity_ns02_summary,
        R.string.feature_networksecurity_ns02_does_not_prove,
    ),
    "netsec_ns03" to RuleText(
        R.string.feature_networksecurity_ns03_title,
        R.string.feature_networksecurity_ns03_summary,
        R.string.feature_networksecurity_ns03_does_not_prove,
    ),
    "netsec_ns04" to RuleText(
        R.string.feature_networksecurity_ns04_title,
        R.string.feature_networksecurity_ns04_summary,
        R.string.feature_networksecurity_ns04_does_not_prove,
    ),
)

/**
 * A finding in words, or null for a key or label this module has no words for (the JVM test checks that every
 * output of rules NS-01..NS-04 has them, and at least one action).
 */
fun Finding.toItem(): FindingItem? {
    val key = explanation.summary.key.removeSuffix("_summary")
    val rule = RULE_TEXT[key]
    val label = classification.labelRes()
    val knownKeys = explanation.whyClassified.key == WHY_NETWORK_SETTING &&
        explanation.whatThisDoesNotProve?.key == "${key}_does_not_prove"
    return if (rule == null || label == null || !knownKeys) {
        null
    } else {
        FindingItem(
            ruleId = ruleId,
            title = rule.title,
            label = label,
            summary = rule.summary,
            why = R.string.feature_networksecurity_why_network_setting,
            evidence = evidence.map { it.toLine() },
            doesNotShow = rule.doesNotShow,
            actions = explanation.recommendedActions.filter { it.labelRes() != null },
        )
    }
}

/** The one "why" key of the network rules. */
private const val WHY_NETWORK_SETTING = "netsec_why_network_setting"

/** Only "For your information" can occur: level-1 network evidence caps at Informational (plan §4). */
@StringRes
fun Classification.labelRes(): Int? = when (this) {
    Classification.INFORMATIONAL -> R.string.feature_networksecurity_label_informational

    Classification.NORMAL, Classification.SUSPICIOUS, Classification.HIGH_RISK, Classification.CONFIRMED_THREAT ->
        null
}

private fun EvidenceItem.toLine(): EvidenceLine = EvidenceLine(
    text = when (kind) {
        EvidenceKind.WIFI_SECURITY_TYPE -> R.string.feature_networksecurity_evidence_security_type
        EvidenceKind.CAPTIVE_PORTAL -> R.string.feature_networksecurity_evidence_sign_in
        else -> R.string.feature_networksecurity_evidence_proxy
    },
    argument = detail["securityType"]
        ?.let { name -> WifiSecurity.entries.firstOrNull { it.name == name } }
        ?.textRes()
        ?.takeIf { kind == EvidenceKind.WIFI_SECURITY_TYPE },
    source = source.nameRes(),
    checkedAt = window.end,
)

/** Where a network evidence item came from. App sources never occur on this screen. */
@StringRes
fun EvidenceSource.nameRes(): Int = when (this) {
    EvidenceSource.WIFI_INFO -> R.string.feature_networksecurity_source_wifi_info
    EvidenceSource.LINK_PROPERTIES -> R.string.feature_networksecurity_source_link_properties
    else -> R.string.feature_networksecurity_source_network_capabilities
}

/** The button label; null for the app actions, which belong to App Security. */
@StringRes
fun UserAction.labelRes(): Int? = when (this) {
    UserAction.WIFI_SETTINGS -> R.string.feature_networksecurity_action_wifi

    UserAction.APP_INFO,
    UserAction.ACCESSIBILITY_SETTINGS,
    UserAction.NOTIFICATION_ACCESS_SETTINGS,
    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS,
    UserAction.RESET_BASELINE,
    -> null
}
