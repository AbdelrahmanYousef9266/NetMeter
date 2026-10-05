package com.teckflame.netmeter.core.domain.model.network

/**
 * The connected Wi-Fi network (FR-NET-004). There are deliberately no SSID or BSSID fields: V0.2 requests no
 * location permission, which Android requires for them (OD-019, ADR-0012).
 */
data class WifiConnection(
    val rssiDbm: Fact<Int>,
    val signalQuality: Fact<SignalQuality>,
    val frequencyMhz: Fact<Int>,
    val band: Fact<WifiBand>,
    val linkSpeedMbps: Fact<Int>,
    val transmitLinkSpeedMbps: Fact<Int>,
    val receiveLinkSpeedMbps: Fact<Int>,
    val standard: Fact<WifiStandard>,
    val security: Fact<WifiSecurity>,
)

/** Signal quality derived from Android's signal level for the device. */
enum class SignalQuality { EXCELLENT, GOOD, FAIR, WEAK }

enum class WifiBand { GHZ_2_4, GHZ_5, GHZ_6, GHZ_60 }

/** IEEE 802.11 generation of the connection. */
enum class WifiStandard { LEGACY, WIFI_4, WIFI_5, WIFI_6, WIFI_7, WIGIG }

/** Security type of the connection, as Android reports it (Android 12+). A fact only, not an assessment. */
enum class WifiSecurity {
    OPEN,
    ENHANCED_OPEN,
    WEP,
    WPA_PERSONAL,
    WPA3_PERSONAL,
    WPA_ENTERPRISE,
    WPA3_ENTERPRISE,
    WPA3_ENTERPRISE_192_BIT,
    WAPI_PERSONAL,
    WAPI_ENTERPRISE,
    PASSPOINT,
    OSEN,
    DPP,
}
