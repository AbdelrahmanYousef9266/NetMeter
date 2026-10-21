package com.teckflame.netmeter.feature.networksecurity

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import java.time.Instant

/** Screen states built through the real rules and presentation, as the ViewModel builds them. */
internal object NetworkSecurityFixtures {
    val checkedAt: Instant = Instant.parse("2026-10-11T12:00:00Z")

    /** The owner's home Wi-Fi as the step 6 phone check read it: WPA/WPA2, verified, nothing set, no findings. */
    val home = NetworkSecuritySnapshot(
        transport = NetworkSecurityTransport.WIFI,
        securityType = Fact.Known(WifiSecurity.WPA_PERSONAL),
        validated = true,
        captivePortal = false,
        privateDns = PrivateDnsStatus.NOT_IN_USE,
        proxySet = false,
    )

    /** Every rule fires: an open network that asks to sign in, with a proxy (NS-01, NS-03, NS-04). */
    val open = home.copy(
        securityType = Fact.Known(WifiSecurity.OPEN),
        validated = false,
        captivePortal = true,
        proxySet = true,
    )

    val wep = home.copy(securityType = Fact.Known(WifiSecurity.WEP))

    val olderAndroid = home.copy(securityType = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)))

    val unknownType = home.copy(securityType = Fact.Unavailable(UnavailableReason.NotProvided))

    val mobileData = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER)

    val noNetwork = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE)

    fun state(snapshot: NetworkSecuritySnapshot, expanded: Set<String> = emptySet(), limitsExpanded: Boolean = true) =
        NetworkSecurityUiState(
            content = NetworkSecurityCheck(snapshot, TestFindingRules.network.evaluate(snapshot, checkedAt))
                .toContent(),
            expandedFindings = expanded,
            limitsExpanded = limitsExpanded,
        )

    /** The screen's label for every security type (UI/UX spec §3e, OD-064). */
    val typeLabels: Map<WifiSecurity, String> = mapOf(
        WifiSecurity.OPEN to "Open (no password)",
        WifiSecurity.ENHANCED_OPEN to "Enhanced Open (encrypted, no password)",
        WifiSecurity.WEP to "WEP",
        WifiSecurity.WPA_PERSONAL to "WPA/WPA2-Personal (password)",
        WifiSecurity.WPA3_PERSONAL to "WPA3-Personal",
        WifiSecurity.WPA_ENTERPRISE to "WPA/WPA2-Enterprise",
        WifiSecurity.WPA3_ENTERPRISE to "WPA3-Enterprise",
        WifiSecurity.WPA3_ENTERPRISE_192_BIT to "WPA3-Enterprise 192-bit",
        WifiSecurity.WAPI_PERSONAL to "WAPI-Personal",
        WifiSecurity.WAPI_ENTERPRISE to "WAPI-Enterprise",
        WifiSecurity.PASSPOINT to "Passpoint",
        WifiSecurity.OSEN to "OSEN",
        WifiSecurity.DPP to "Wi-Fi Easy Connect (DPP)",
    )

    /** OD-065 on screen. */
    val privateDnsLabels: Map<PrivateDnsStatus, String> = mapOf(
        PrivateDnsStatus.IN_USE_PROVIDER_SET to "In use (provider set)",
        PrivateDnsStatus.IN_USE_AUTOMATIC to "In use (automatic)",
        PrivateDnsStatus.NOT_IN_USE to "Not in use on this network",
        PrivateDnsStatus.NOT_AVAILABLE to "Android didn't report it",
    )

    const val LIMITS_CHECKS = "NetLucid checks only the Wi-Fi network you're connected to now: its security type " +
        "(Android 12 and later), whether it asks you to sign in, whether Private DNS is in use, and whether a proxy " +
        "is set."
    const val LIMITS_WPA = "Android reports WPA and WPA2 as one type, so NetLucid can't tell which of the two this " +
        "network uses."
    const val LIMITS_NO_DEVICES = "NetLucid doesn't look for other devices on the network and doesn't test your router."
    const val LIMITS_NO_FINDINGS = "No findings doesn't mean nothing is wrong. NetLucid can only check what Android " +
        "lets it see."
}
