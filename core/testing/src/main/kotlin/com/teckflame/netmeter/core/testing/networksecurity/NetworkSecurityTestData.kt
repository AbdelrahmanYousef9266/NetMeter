package com.teckflame.netmeter.core.testing.networksecurity

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus

/** Network-security fixtures (V0.6). No SSID, BSSID, address, or host name exists in the model to put here. */
object NetworkSecurityTestData {
    /** What probe P18/P20 read on the owner's home Wi-Fi (2026-10-11): WPA/WPA2 (PSK), validated, nothing set. */
    val homeWifi = NetworkSecuritySnapshot(
        transport = NetworkSecurityTransport.WIFI,
        securityType = Fact.Known(WifiSecurity.WPA_PERSONAL),
        validated = true,
        captivePortal = false,
        privateDns = PrivateDnsStatus.NOT_IN_USE,
        proxySet = false,
    )

    val openWifi = homeWifi.copy(securityType = Fact.Known(WifiSecurity.OPEN))

    val wepWifi = homeWifi.copy(securityType = Fact.Known(WifiSecurity.WEP))

    /** A network that asks the user to sign in, before sign-in: not validated. */
    val signInWifi = homeWifi.copy(
        securityType = Fact.Known(WifiSecurity.OPEN),
        validated = false,
        captivePortal = true,
    )

    val proxyWifi = homeWifi.copy(proxySet = true)

    /** API 29–30: Android gives no security type without location (OD-057). */
    val olderAndroidWifi = homeWifi.copy(securityType = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)))

    /** Android reported the security type as unknown. */
    val unknownTypeWifi = homeWifi.copy(securityType = Fact.Unavailable(UnavailableReason.NotProvided))

    val mobileData = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER)

    val noNetwork = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE)

    /** Every security-type value the snapshot can hold: each [WifiSecurity], not available, and unknown. */
    val allSecurityTypes: List<Fact<WifiSecurity>> = WifiSecurity.entries.map { Fact.Known(it) } +
        Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)) +
        Fact.Unavailable(UnavailableReason.NotProvided)

    /** Every combination of field values (3 transports × 15 types × 2 × 2 × 4 × 2 = 1,440 snapshots). */
    val allSnapshots: List<NetworkSecuritySnapshot> = NetworkSecurityTransport.entries.flatMap { transport ->
        allSecurityTypes.flatMap { type ->
            listOf(false, true).flatMap { validated ->
                listOf(false, true).flatMap { captive ->
                    PrivateDnsStatus.entries.flatMap { dns ->
                        listOf(false, true).map { proxy ->
                            NetworkSecuritySnapshot(transport, type, validated, captive, dns, proxy)
                        }
                    }
                }
            }
        }
    }
}
