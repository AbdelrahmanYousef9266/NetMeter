package com.teckflame.netmeter.core.data.source.network

/*
 * Plain-Kotlin copies of what Android reports, taken inside the data sources. They keep Android types out of the
 * mapping logic, so NetworkMapper can be tested on the JVM. Values are as Android reports them, including its
 * "unknown" markers (-1, 0, -127); the mapper turns those into Fact.Unavailable.
 */

/** The default network's capabilities and link properties. */
internal data class RawDefaultNetwork(
    /** `NetworkCapabilities.TRANSPORT_*` values the network has. */
    val transports: Set<Int>,
    val notMetered: Boolean,
    /** `null` below Android 11 (API 30). */
    val temporarilyNotMetered: Boolean?,
    val validated: Boolean,
    val notRoaming: Boolean,
    val link: RawLinkProperties,
)

internal data class RawLinkProperties(
    val interfaceName: String?,
    val addresses: List<RawAddress>,
    /** Host addresses as `InetAddress.getHostAddress()` returns them. */
    val dnsServers: List<String>,
    val privateDnsActive: Boolean,
    val privateDnsServerName: String?,
    /** 0 when unknown. */
    val mtu: Int,
    val proxyHost: String?,
    val proxyPort: Int,
)

internal data class RawAddress(val hostAddress: String, val prefixLength: Int, val isIpv6: Boolean)

/** The connected Wi-Fi network as `WifiInfo` reports it. SSID and BSSID are deliberately not copied (OD-019). */
internal data class RawWifiInfo(
    /** -127 (`INVALID_RSSI` in AOSP) when unknown. */
    val rssi: Int,
    /** Android's signal level for this device, and the device's maximum level. `null` when not computed. */
    val signalLevel: Int?,
    val maxSignalLevel: Int?,
    /** MHz; -1 or 0 when unknown. */
    val frequencyMhz: Int,
    /** Mbps; -1 (`WifiInfo.LINK_SPEED_UNKNOWN`) when unknown. */
    val linkSpeedMbps: Int,
    val transmitLinkSpeedMbps: Int,
    val receiveLinkSpeedMbps: Int,
    /** `ScanResult.WIFI_STANDARD_*`; `null` below Android 11 (API 30). */
    val wifiStandard: Int?,
    /** `WifiInfo.SECURITY_TYPE_*`; `null` below Android 12 (API 31). */
    val securityType: Int?,
)
