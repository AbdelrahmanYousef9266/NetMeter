package com.teckflame.netmeter.core.domain.model.networksecurity

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity

/*
 * Network security (FR-NETSEC-001, -002, -004; V0.6 Plan §2–§5, OD-058, OD-059, OD-064, OD-065). Only what probe
 * P18/P20 proved readable without a location permission. There is deliberately no SSID, BSSID, MAC or IP address,
 * DNS host name, or proxy host anywhere in this model: it identifies no network and no device.
 */

/** Whether a Wi-Fi network is connected; Network Security checks only the connected Wi-Fi network (plan §7). */
enum class NetworkSecurityTransport {
    /** A Wi-Fi network is connected; it may not be the default network, for example while it asks to sign in. */
    WIFI,

    /** No Wi-Fi network, but another network (mobile data, Ethernet, ...). */
    OTHER,

    /** No network at all. */
    NONE,
}

/**
 * Private DNS as the public `LinkProperties` signals show it (OD-065). The user's setting (Off / Automatic /
 * provider hostname) is **not** readable through a public API, and NetMeter never reads hidden settings: probe P20
 * showed that Off and Automatic on a network without DNS over TLS give the same signals, so no value claims a mode.
 */
enum class PrivateDnsStatus {
    /** In use, with a provider host name set (the hostname mode). The host name itself is not kept. */
    IN_USE_PROVIDER_SET,

    /** In use, without a host name: Android uses DNS over TLS with the network's own DNS servers. */
    IN_USE_AUTOMATIC,

    /** Not in use on this network (the setting may be Off, or Automatic on a network that does not offer it). */
    NOT_IN_USE,

    /** Android did not provide the link properties. */
    NOT_AVAILABLE,
    ;

    companion object {
        /**
         * OD-065 mapping from `isPrivateDnsActive()` ([active]) and whether `getPrivateDnsServerName()` is set
         * ([serverNameSet]); null when Android did not provide the link properties. Inactive is never "in use", even
         * with a host name: only what Android actually uses is reported.
         */
        fun fromSignals(active: Boolean?, serverNameSet: Boolean?): PrivateDnsStatus = when {
            active == null || serverNameSet == null -> NOT_AVAILABLE
            !active -> NOT_IN_USE
            serverNameSet -> IN_USE_PROVIDER_SET
            else -> IN_USE_AUTOMATIC
        }
    }
}

/**
 * The connected Wi-Fi network's security facts, read while Network Security is visible (OD-059: never stored).
 *
 * @property securityType `Known` on API 31+; `Unavailable(RequiresAndroidApi(31))` on API 29–30 ("Not available on
 *   this device", OD-057); `Unavailable(NotProvided)` when Android reports the type as unknown. PSK is
 *   [WifiSecurity.WPA_PERSONAL] (WPA and WPA2 are one type, OD-064), SAE is [WifiSecurity.WPA3_PERSONAL], OWE is
 *   [WifiSecurity.ENHANCED_OPEN].
 * @property validated Android has verified internet access on the Wi-Fi network (`NET_CAPABILITY_VALIDATED`).
 * @property captivePortal The Wi-Fi network asks the user to sign in (`NET_CAPABILITY_CAPTIVE_PORTAL`).
 * @property proxySet A proxy is set for the Wi-Fi network. Only whether it is set: the host is not part of this model.
 */
data class NetworkSecuritySnapshot(
    val transport: NetworkSecurityTransport,
    val securityType: Fact<WifiSecurity>,
    val validated: Boolean,
    val captivePortal: Boolean,
    val privateDns: PrivateDnsStatus,
    val proxySet: Boolean,
) {
    companion object {
        /** No Wi-Fi network connected; the Wi-Fi facts are not applicable and no rule is evaluated. */
        fun withoutWifi(transport: NetworkSecurityTransport): NetworkSecuritySnapshot {
            require(transport != NetworkSecurityTransport.WIFI) { "Use the constructor for a Wi-Fi network" }
            return NetworkSecuritySnapshot(
                transport = transport,
                securityType = Fact.Unavailable(UnavailableReason.NotProvided),
                validated = false,
                captivePortal = false,
                privateDns = PrivateDnsStatus.NOT_AVAILABLE,
                proxySet = false,
            )
        }
    }
}

/** What Network Security shows: the facts and the findings rules NS-01..NS-04 made from them. */
data class NetworkSecurityCheck(val snapshot: NetworkSecuritySnapshot, val findings: List<Finding>)
