package com.teckflame.netmeter.core.data.source.network

import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.SignalQuality
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiBand
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.network.WifiStandard
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-NET-004: mapping of `WifiInfo` values. */
class WifiInfoMapperTest {
    private val notProvided = Fact.Unavailable(UnavailableReason.NotProvided)

    private fun wifi(
        rssi: Int = -58,
        signalLevel: Int? = 3,
        maxSignalLevel: Int? = 4,
        frequencyMhz: Int = 5180,
        linkSpeedMbps: Int = 866,
        wifiStandard: Int? = ScanResult.WIFI_STANDARD_11AX,
        securityType: Int? = WifiInfo.SECURITY_TYPE_SAE,
    ) = RawWifiInfo(
        rssi = rssi,
        signalLevel = signalLevel,
        maxSignalLevel = maxSignalLevel,
        frequencyMhz = frequencyMhz,
        linkSpeedMbps = linkSpeedMbps,
        transmitLinkSpeedMbps = 866,
        receiveLinkSpeedMbps = 780,
        wifiStandard = wifiStandard,
        securityType = securityType,
    )

    private fun band(mhz: Int) = WifiInfoMapper.toDomain(wifi(frequencyMhz = mhz)).band

    private fun quality(level: Int?, max: Int? = 4) =
        WifiInfoMapper.toDomain(wifi(signalLevel = level, maxSignalLevel = max)).signalQuality

    @Test
    fun wifiValues() {
        val wifi = WifiInfoMapper.toDomain(wifi())

        assertEquals(Fact.Known(-58), wifi.rssiDbm)
        assertEquals(Fact.Known(SignalQuality.GOOD), wifi.signalQuality)
        assertEquals(Fact.Known(5180), wifi.frequencyMhz)
        assertEquals(Fact.Known(WifiBand.GHZ_5), wifi.band)
        assertEquals(Fact.Known(866), wifi.linkSpeedMbps)
        assertEquals(Fact.Known(866), wifi.transmitLinkSpeedMbps)
        assertEquals(Fact.Known(780), wifi.receiveLinkSpeedMbps)
        assertEquals(Fact.Known(WifiStandard.WIFI_6), wifi.standard)
        assertEquals(Fact.Known(WifiSecurity.WPA3_PERSONAL), wifi.security)
    }

    @Test
    fun unknownValuesAreNotProvided() {
        val raw = wifi(
            rssi = -127, // INVALID_RSSI in AOSP; not a public SDK constant
            signalLevel = null,
            frequencyMhz = -1,
            linkSpeedMbps = WifiInfo.LINK_SPEED_UNKNOWN,
            wifiStandard = ScanResult.WIFI_STANDARD_UNKNOWN,
            securityType = WifiInfo.SECURITY_TYPE_UNKNOWN,
        )

        val wifi = WifiInfoMapper.toDomain(raw)

        assertEquals(notProvided, wifi.rssiDbm)
        assertEquals(notProvided, wifi.signalQuality)
        assertEquals(notProvided, wifi.frequencyMhz)
        assertEquals(notProvided, wifi.band)
        assertEquals(notProvided, wifi.linkSpeedMbps)
        assertEquals(notProvided, wifi.standard)
        assertEquals(notProvided, wifi.security)
    }

    @Test
    fun standardAndSecurityNeedNewerAndroid() {
        val wifi = WifiInfoMapper.toDomain(wifi(wifiStandard = null, securityType = null))

        assertEquals(Fact.Unavailable(UnavailableReason.RequiresAndroidApi(30)), wifi.standard)
        assertEquals(Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)), wifi.security)
    }

    @Test
    fun bandBoundaries() {
        assertEquals(Fact.Known(WifiBand.GHZ_2_4), band(2412))
        assertEquals(Fact.Known(WifiBand.GHZ_2_4), band(2484))
        assertEquals(Fact.Known(WifiBand.GHZ_5), band(5180))
        assertEquals(Fact.Known(WifiBand.GHZ_5), band(5825))
        assertEquals(Fact.Known(WifiBand.GHZ_6), band(5955))
        assertEquals(Fact.Known(WifiBand.GHZ_6), band(7115))
        assertEquals(Fact.Known(WifiBand.GHZ_60), band(60480))
        assertEquals(notProvided, band(3600))
    }

    @Test
    fun signalQualityFromDeviceLevel() {
        assertEquals(Fact.Known(SignalQuality.EXCELLENT), quality(4))
        assertEquals(Fact.Known(SignalQuality.GOOD), quality(3))
        assertEquals(Fact.Known(SignalQuality.FAIR), quality(2))
        assertEquals(Fact.Known(SignalQuality.WEAK), quality(1))
        assertEquals(Fact.Known(SignalQuality.WEAK), quality(0))
        assertEquals(notProvided, quality(5))
        assertEquals(notProvided, quality(1, max = 0))
        assertEquals(notProvided, quality(1, max = null))
    }

    @Test
    fun everyDomainValueIsReachable() {
        assertEquals(WifiSecurity.entries.toSet(), WifiInfoMapper.SECURITY_TYPES.values.toSet())
        assertEquals(WifiStandard.entries.toSet(), WifiInfoMapper.WIFI_STANDARDS.values.toSet())
    }

    /** The literals in WifiInfoMapper must equal the SDK constants (inlined at compile time from android.jar). */
    @Test
    fun literalsMatchPlatformConstants() {
        assertEquals(
            mapOf(
                ScanResult.WIFI_STANDARD_LEGACY to WifiStandard.LEGACY,
                ScanResult.WIFI_STANDARD_11N to WifiStandard.WIFI_4,
                ScanResult.WIFI_STANDARD_11AC to WifiStandard.WIFI_5,
                ScanResult.WIFI_STANDARD_11AX to WifiStandard.WIFI_6,
                ScanResult.WIFI_STANDARD_11AD to WifiStandard.WIGIG,
                ScanResult.WIFI_STANDARD_11BE to WifiStandard.WIFI_7,
            ),
            WifiInfoMapper.WIFI_STANDARDS,
        )
        assertEquals(
            mapOf(
                WifiInfo.SECURITY_TYPE_OPEN to WifiSecurity.OPEN,
                WifiInfo.SECURITY_TYPE_WEP to WifiSecurity.WEP,
                WifiInfo.SECURITY_TYPE_PSK to WifiSecurity.WPA_PERSONAL,
                WifiInfo.SECURITY_TYPE_EAP to WifiSecurity.WPA_ENTERPRISE,
                WifiInfo.SECURITY_TYPE_SAE to WifiSecurity.WPA3_PERSONAL,
                WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT to WifiSecurity.WPA3_ENTERPRISE_192_BIT,
                WifiInfo.SECURITY_TYPE_OWE to WifiSecurity.ENHANCED_OPEN,
                WifiInfo.SECURITY_TYPE_WAPI_PSK to WifiSecurity.WAPI_PERSONAL,
                WifiInfo.SECURITY_TYPE_WAPI_CERT to WifiSecurity.WAPI_ENTERPRISE,
                WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE to WifiSecurity.WPA3_ENTERPRISE,
                WifiInfo.SECURITY_TYPE_OSEN to WifiSecurity.OSEN,
                WifiInfo.SECURITY_TYPE_PASSPOINT_R1_R2 to WifiSecurity.PASSPOINT,
                WifiInfo.SECURITY_TYPE_PASSPOINT_R3 to WifiSecurity.PASSPOINT,
                WifiInfo.SECURITY_TYPE_DPP to WifiSecurity.DPP,
            ),
            WifiInfoMapper.SECURITY_TYPES,
        )
    }
}
