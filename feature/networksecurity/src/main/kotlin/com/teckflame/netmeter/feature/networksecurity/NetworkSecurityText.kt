package com.teckflame.netmeter.feature.networksecurity

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import com.teckflame.netmeter.core.designsystem.R as DesignR

/*
 * Network Security in words (UI-SCR-050, UI/UX spec §3e; OD-058, OD-064, OD-065). The domain holds enums, booleans,
 * and explanation keys; every word the user reads is a string resource of this module. Pure functions, so the JVM
 * test checks every security type, every Private DNS status, and that every rule output has words and an action.
 * Gate 14 reads this file's literals too (they are keys, not text). Nothing here can show a network name, an
 * address, or a host: the snapshot holds none.
 */

/** The screen's content for one check. */
internal fun NetworkSecurityCheck.toContent(): NetworkSecurityContent = when (snapshot.transport) {
    NetworkSecurityTransport.WIFI -> NetworkSecurityContent.Wifi(
        facts = snapshot.facts(),
        findings = findings.mapNotNull { it.toItem() },
    )

    NetworkSecurityTransport.OTHER -> NetworkSecurityContent.NotOnWifi(noNetwork = false)

    NetworkSecurityTransport.NONE -> NetworkSecurityContent.NotOnWifi(noNetwork = true)
}

private fun NetworkSecuritySnapshot.facts(): List<FactRow> = listOf(
    securityRow(securityType),
    FactRow(
        R.string.feature_networksecurity_label_internet,
        if (validated) {
            R.string.feature_networksecurity_internet_verified
        } else {
            R.string.feature_networksecurity_internet_not_verified
        },
    ),
    FactRow(
        R.string.feature_networksecurity_label_sign_in,
        if (captivePortal) {
            R.string.feature_networksecurity_sign_in_needed
        } else {
            R.string.feature_networksecurity_sign_in_not_needed
        },
    ),
    FactRow(R.string.feature_networksecurity_label_private_dns, privateDns.textRes()),
    FactRow(
        R.string.feature_networksecurity_label_proxy,
        if (proxySet) R.string.feature_networksecurity_proxy_set else R.string.feature_networksecurity_proxy_not_set,
        opensNetwork = proxySet,
    ),
)

/** The security type row: a type (OD-064), "Not available on this device" with why (API 29–30), or unknown. */
internal fun securityRow(type: Fact<WifiSecurity>): FactRow = when (type) {
    is Fact.Known -> FactRow(R.string.feature_networksecurity_label_security, type.value.textRes())

    is Fact.Unavailable -> if (type.reason is UnavailableReason.RequiresAndroidApi) {
        FactRow(
            label = R.string.feature_networksecurity_label_security,
            value = R.string.feature_networksecurity_type_not_available,
            note = R.string.feature_networksecurity_type_not_available_why,
        )
    } else {
        FactRow(R.string.feature_networksecurity_label_security, R.string.feature_networksecurity_not_reported)
    }
}

/** OD-064: PSK is "WPA/WPA2-Personal (password)", never "WPA2"; SAE "WPA3-Personal"; OWE "Enhanced Open". */
@StringRes
internal fun WifiSecurity.textRes(): Int = when (this) {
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

/** OD-065: what Android uses on this network, never the chosen setting (Off and Automatic can look the same). */
@StringRes
internal fun PrivateDnsStatus.textRes(): Int = when (this) {
    PrivateDnsStatus.IN_USE_PROVIDER_SET -> R.string.feature_networksecurity_private_dns_provider
    PrivateDnsStatus.IN_USE_AUTOMATIC -> R.string.feature_networksecurity_private_dns_automatic
    PrivateDnsStatus.NOT_IN_USE -> R.string.feature_networksecurity_private_dns_not_in_use
    PrivateDnsStatus.NOT_AVAILABLE -> R.string.feature_networksecurity_not_reported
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
internal fun Finding.toItem(): FindingItem? {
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
internal fun Classification.labelRes(): Int? = when (this) {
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
internal fun EvidenceSource.nameRes(): Int = when (this) {
    EvidenceSource.WIFI_INFO -> R.string.feature_networksecurity_source_wifi_info
    EvidenceSource.LINK_PROPERTIES -> R.string.feature_networksecurity_source_link_properties
    else -> R.string.feature_networksecurity_source_network_capabilities
}

/** The button label; null for the app actions, which belong to App Security. */
@StringRes
internal fun UserAction.labelRes(): Int? = when (this) {
    UserAction.WIFI_SETTINGS -> R.string.feature_networksecurity_action_wifi

    UserAction.APP_INFO,
    UserAction.ACCESSIBILITY_SETTINGS,
    UserAction.NOTIFICATION_ACCESS_SETTINGS,
    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS,
    -> null
}

/** "What NetMeter checks" on this screen (plan §4, OD-064); the last line is the shared, approved one. */
internal val NetworkSecurityLimits: List<Int> = listOf(
    R.string.feature_networksecurity_limits_checks,
    R.string.feature_networksecurity_limits_wpa,
    R.string.feature_networksecurity_limits_no_devices,
    DesignR.string.core_designsystem_limits_no_findings,
)
