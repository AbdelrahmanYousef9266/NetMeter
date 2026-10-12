package com.teckflame.netmeter.feature.networksecurity

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import com.teckflame.netmeter.core.findingui.network.textRes
import com.teckflame.netmeter.core.findingui.network.toItem
import com.teckflame.netmeter.core.designsystem.R as DesignR

/*
 * Network Security in words (UI-SCR-050, UI/UX spec §3e; OD-058, OD-064, OD-065). The domain holds enums, booleans,
 * and explanation keys; every word the user reads is a string resource. The finding texts and the security-type
 * names moved to `:core:findingui` in V0.7 step 10 (OD-074, identical text); the facts stay here. Pure functions,
 * so the JVM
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

/** OD-065: what Android uses on this network, never the chosen setting (Off and Automatic can look the same). */
@StringRes
internal fun PrivateDnsStatus.textRes(): Int = when (this) {
    PrivateDnsStatus.IN_USE_PROVIDER_SET -> R.string.feature_networksecurity_private_dns_provider
    PrivateDnsStatus.IN_USE_AUTOMATIC -> R.string.feature_networksecurity_private_dns_automatic
    PrivateDnsStatus.NOT_IN_USE -> R.string.feature_networksecurity_private_dns_not_in_use
    PrivateDnsStatus.NOT_AVAILABLE -> R.string.feature_networksecurity_not_reported
}

/** "What NetMeter checks" on this screen (plan §4, OD-064); the last line is the shared, approved one. */
internal val NetworkSecurityLimits: List<Int> = listOf(
    R.string.feature_networksecurity_limits_checks,
    R.string.feature_networksecurity_limits_wpa,
    R.string.feature_networksecurity_limits_no_devices,
    DesignR.string.core_designsystem_limits_no_findings,
)
