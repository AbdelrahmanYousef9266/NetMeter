package com.teckflame.netmeter.core.data.source.network

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.SignalQuality
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiBand
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.network.WifiStandard

/**
 * Converts what `WifiInfo` reports into domain facts (FR-NET-004). Pure Kotlin, so every rule is JVM-tested.
 *
 * Platform constant values are written as literals with their names, because the Wi-Fi standard and security
 * constants exist only from API 30 and 31 and the app supports API 29. WifiInfoMapperTest checks each literal
 * against the SDK constant.
 */
internal object WifiInfoMapper {
    fun toDomain(raw: RawWifiInfo): WifiConnection {
        val frequency = raw.frequencyMhz.takeIf { it > 0 }
        return WifiConnection(
            rssiDbm = raw.rssi.takeIf { it in VALID_RSSI }?.let { Fact.Known(it) } ?: NOT_PROVIDED,
            signalQuality = signalQuality(raw.signalLevel, raw.maxSignalLevel),
            frequencyMhz = frequency?.let { Fact.Known(it) } ?: NOT_PROVIDED,
            band = frequency?.let(::band)?.let { Fact.Known(it) } ?: NOT_PROVIDED,
            linkSpeedMbps = linkSpeed(raw.linkSpeedMbps),
            transmitLinkSpeedMbps = linkSpeed(raw.transmitLinkSpeedMbps),
            receiveLinkSpeedMbps = linkSpeed(raw.receiveLinkSpeedMbps),
            standard = lookUp(raw.wifiStandard, WIFI_STANDARDS, minApi = API_30),
            security = security(raw.securityType),
        )
    }

    /**
     * `WifiInfo.SECURITY_TYPE_*` as a fact: `null` (below API 31) is "requires Android 12", an unmapped value or
     * SECURITY_TYPE_UNKNOWN (-1) is "not provided". Network Security uses it too (V0.6, OD-057, OD-064).
     */
    fun security(raw: Int?): Fact<WifiSecurity> = lookUp(raw, SECURITY_TYPES, minApi = API_31)

    /** `null` means the platform below [minApi] has no such value; an unmapped value means unknown. */
    private fun <T> lookUp(raw: Int?, table: Map<Int, T>, minApi: Int): Fact<T> = when (raw) {
        null -> Fact.Unavailable(UnavailableReason.RequiresAndroidApi(minApi))
        else -> table[raw]?.let { Fact.Known(it) } ?: NOT_PROVIDED
    }

    /** Quality from the device's own signal level, so it follows the device's thresholds. */
    private fun signalQuality(level: Int?, maxLevel: Int?): Fact<SignalQuality> {
        val fraction = levelFraction(level, maxLevel) ?: return NOT_PROVIDED
        val quality = when {
            fraction >= 1f -> SignalQuality.EXCELLENT
            fraction >= GOOD_FRACTION -> SignalQuality.GOOD
            fraction >= FAIR_FRACTION -> SignalQuality.FAIR
            else -> SignalQuality.WEAK
        }
        return Fact.Known(quality)
    }

    /** [level] as a fraction of [maxLevel], or `null` when either is missing or out of range. */
    private fun levelFraction(level: Int?, maxLevel: Int?): Float? {
        val max = maxLevel?.takeIf { it > 0 } ?: return null
        return level?.takeIf { it in 0..max }?.let { it.toFloat() / max }
    }

    private fun band(frequencyMhz: Int): WifiBand? = when (frequencyMhz) {
        in BAND_2_4_GHZ -> WifiBand.GHZ_2_4
        in BAND_5_GHZ -> WifiBand.GHZ_5
        in BAND_6_GHZ -> WifiBand.GHZ_6
        in BAND_60_GHZ -> WifiBand.GHZ_60
        else -> null
    }

    private fun linkSpeed(mbps: Int): Fact<Int> = mbps.takeIf { it > 0 }?.let { Fact.Known(it) } ?: NOT_PROVIDED

    private const val API_30 = 30
    private const val API_31 = 31
    private const val GOOD_FRACTION = 0.7f
    private const val FAIR_FRACTION = 0.5f
    private val NOT_PROVIDED = Fact.Unavailable(UnavailableReason.NotProvided)

    /** Android reports -127 (`INVALID_RSSI` in AOSP, not public) when the RSSI is unknown; real values are negative. */
    private val VALID_RSSI = -126..-1
    private val BAND_2_4_GHZ = 2400..2500
    private val BAND_5_GHZ = 4900..5900
    private val BAND_6_GHZ = 5925..7125
    private val BAND_60_GHZ = 57000..71000

    /** `ScanResult.WIFI_STANDARD_*` (API 30). 0 is WIFI_STANDARD_UNKNOWN. */
    internal val WIFI_STANDARDS: Map<Int, WifiStandard> = mapOf(
        1 to WifiStandard.LEGACY, // WIFI_STANDARD_LEGACY
        4 to WifiStandard.WIFI_4, // WIFI_STANDARD_11N
        5 to WifiStandard.WIFI_5, // WIFI_STANDARD_11AC
        6 to WifiStandard.WIFI_6, // WIFI_STANDARD_11AX
        7 to WifiStandard.WIGIG, // WIFI_STANDARD_11AD
        8 to WifiStandard.WIFI_7, // WIFI_STANDARD_11BE
    )

    /** `WifiInfo.SECURITY_TYPE_*` (API 31). -1 is SECURITY_TYPE_UNKNOWN. */
    internal val SECURITY_TYPES: Map<Int, WifiSecurity> = mapOf(
        0 to WifiSecurity.OPEN, // SECURITY_TYPE_OPEN
        1 to WifiSecurity.WEP, // SECURITY_TYPE_WEP
        2 to WifiSecurity.WPA_PERSONAL, // SECURITY_TYPE_PSK
        3 to WifiSecurity.WPA_ENTERPRISE, // SECURITY_TYPE_EAP
        4 to WifiSecurity.WPA3_PERSONAL, // SECURITY_TYPE_SAE
        5 to WifiSecurity.WPA3_ENTERPRISE_192_BIT, // SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT
        6 to WifiSecurity.ENHANCED_OPEN, // SECURITY_TYPE_OWE
        7 to WifiSecurity.WAPI_PERSONAL, // SECURITY_TYPE_WAPI_PSK
        8 to WifiSecurity.WAPI_ENTERPRISE, // SECURITY_TYPE_WAPI_CERT
        9 to WifiSecurity.WPA3_ENTERPRISE, // SECURITY_TYPE_EAP_WPA3_ENTERPRISE
        10 to WifiSecurity.OSEN, // SECURITY_TYPE_OSEN
        11 to WifiSecurity.PASSPOINT, // SECURITY_TYPE_PASSPOINT_R1_R2
        12 to WifiSecurity.PASSPOINT, // SECURITY_TYPE_PASSPOINT_R3
        13 to WifiSecurity.DPP, // SECURITY_TYPE_DPP
    )
}
