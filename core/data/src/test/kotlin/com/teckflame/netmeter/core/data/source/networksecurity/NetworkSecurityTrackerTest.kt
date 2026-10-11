package com.teckflame.netmeter.core.data.source.networksecurity

import com.teckflame.netmeter.core.data.source.network.WifiInfoMapper
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * TC-V06-001, -003, -005 JVM part (FR-NETSEC-001, -002; OD-057, OD-064, OD-065): the mapping for every combination of
 * capabilities and link-property flags, each API branch of the security type, the default-network and Wi-Fi states,
 * and that no host (or any other text) can enter the output.
 */
class NetworkSecurityTrackerTest {
    private var defaultProxy = false
    private val published = mutableListOf<NetworkSecuritySnapshot>()
    private val tracker = NetworkSecurityTracker({ defaultProxy }, { published += it })

    private val homeCaps = RawWifiCapabilities(securityType = PSK, validated = true, captivePortal = false)
    private val homeLink = RawWifiLink(privateDnsActive = false, privateDnsServerNameSet = false, proxySet = false)

    private fun last() = published.last()

    @Test
    fun mappingCoversEveryCombination() {
        val securityTypes = listOf<Int?>(null, -1) + (0..13).toList() + 99
        var combinations = 0
        for (type in securityTypes) {
            for (bits in 0 until 64) {
                val caps = RawWifiCapabilities(type, validated = bits and 1 != 0, captivePortal = bits and 2 != 0)
                val link = RawWifiLink(
                    privateDnsActive = bits and 4 != 0,
                    privateDnsServerNameSet = bits and 8 != 0,
                    proxySet = bits and 16 != 0,
                )
                val defaultProxySet = bits and 32 != 0
                val snapshot = NetworkSecurityMapper.wifi(caps, link, defaultProxySet)
                combinations++

                assertEquals(NetworkSecurityTransport.WIFI, snapshot.transport)
                assertEquals(expectedSecurity(type), snapshot.securityType)
                assertEquals(caps.validated, snapshot.validated)
                assertEquals(caps.captivePortal, snapshot.captivePortal)
                assertEquals(
                    PrivateDnsStatus.fromSignals(link.privateDnsActive, link.privateDnsServerNameSet),
                    snapshot.privateDns,
                )
                assertEquals(link.proxySet || defaultProxySet, snapshot.proxySet)
            }
        }
        assertEquals(17 * 64, combinations)
    }

    private fun expectedSecurity(type: Int?): Fact<WifiSecurity> = when (type) {
        null -> Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31))
        in 0..13 -> Fact.Known(SECURITY_TYPES.getValue(type))
        else -> Fact.Unavailable(UnavailableReason.NotProvided)
    }

    @Test
    fun apiBranchesOfTheSecurityType() {
        // API 29-30: no security type without location ("Not available on this device", OD-057).
        val older = NetworkSecurityMapper.wifi(homeCaps.copy(securityType = null), homeLink, false)
        assertEquals(Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)), older.securityType)
        // API 31+: PSK as probe P18 read it on the phone; WPA and WPA2 are one type (OD-064).
        val home = NetworkSecurityMapper.wifi(homeCaps, homeLink, false)
        assertEquals(Fact.Known(WifiSecurity.WPA_PERSONAL), home.securityType)
        // API 31+ without a WifiInfo, or SECURITY_TYPE_UNKNOWN: unknown, never guessed.
        val unknown = NetworkSecurityMapper.wifi(homeCaps.copy(securityType = -1), homeLink, false)
        assertEquals(Fact.Unavailable(UnavailableReason.NotProvided), unknown.securityType)
    }

    @Test
    fun noDefaultNetworkIsNone() {
        tracker.noDefaultNetwork()
        assertEquals(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE), last())
    }

    @Test
    fun mobileDataIsOther() {
        tracker.onDefaultNetwork(CELLULAR, isWifi = false)
        assertEquals(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER), last())
    }

    @Test
    fun nothingIsPublishedWhileTheWifiNetworkIsStillDescribed() {
        tracker.onDefaultNetwork(WIFI, isWifi = true)
        tracker.onWifiCapabilities(WIFI, homeCaps)
        assertTrue("no flicker through 'not on Wi-Fi' or half-known values", published.isEmpty())
        tracker.onWifiLinkProperties(WIFI, homeLink)
        assertEquals(NetworkSecurityMapper.wifi(homeCaps, homeLink, false), published.single())
    }

    @Test
    fun aSignInNetworkThatIsNotTheDefaultIsStillReported() {
        tracker.onDefaultNetwork(CELLULAR, isWifi = false)
        val signIn = homeCaps.copy(securityType = OPEN, validated = false, captivePortal = true)
        tracker.onWifiCapabilities(WIFI, signIn)
        tracker.onWifiLinkProperties(WIFI, homeLink)
        assertEquals(NetworkSecurityTransport.WIFI, last().transport)
        assertTrue(last().captivePortal)
        assertFalse(last().validated)
    }

    @Test
    fun theDefaultProxyCountsOnlyWhenTheWifiNetworkIsTheDefault() {
        defaultProxy = true
        tracker.onDefaultNetwork(CELLULAR, isWifi = false)
        tracker.onWifiCapabilities(WIFI, homeCaps)
        tracker.onWifiLinkProperties(WIFI, homeLink)
        assertFalse("mobile data's proxy is not the Wi-Fi network's", last().proxySet)

        tracker.onDefaultNetwork(WIFI, isWifi = true)
        assertTrue("a global proxy applies to the Wi-Fi network", last().proxySet)

        defaultProxy = false
        tracker.onWifiLinkProperties(WIFI, homeLink.copy(proxySet = true))
        assertTrue("a proxy set for the Wi-Fi network itself", last().proxySet)
    }

    @Test
    fun theDefaultWifiNetworkIsPreferredWhenThereAreTwo() {
        tracker.onWifiCapabilities(WIFI, homeCaps)
        tracker.onWifiLinkProperties(WIFI, homeLink)
        tracker.onWifiCapabilities(OTHER_WIFI, homeCaps.copy(securityType = OPEN))
        tracker.onWifiLinkProperties(OTHER_WIFI, homeLink)
        tracker.onDefaultNetwork(WIFI, isWifi = true)
        assertEquals(Fact.Known(WifiSecurity.WPA_PERSONAL), last().securityType)
    }

    @Test
    fun losingNetworksFallsBackToOtherThenNone() {
        tracker.onDefaultNetwork(WIFI, isWifi = true)
        tracker.onWifiCapabilities(WIFI, homeCaps)
        tracker.onWifiLinkProperties(WIFI, homeLink)
        tracker.onDefaultNetworkLost(WIFI)
        tracker.onDefaultNetwork(CELLULAR, isWifi = false)
        tracker.onWifiLost(WIFI)
        assertEquals(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER), last())
        tracker.onDefaultNetworkLost(OTHER_WIFI) // not the default network: no change
        assertEquals(NetworkSecurityTransport.OTHER, last().transport)
        tracker.onDefaultNetworkLost(CELLULAR)
        assertEquals(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE), last())
    }

    @Test
    fun noHostOrOtherTextCanEnterTheOutput() {
        // The plain values and the snapshot hold no String: a proxy host, DNS host name, SSID, or address has
        // nowhere to go (the step 6 review decision: no host in the data layer's output).
        listOf(RawWifiCapabilities::class.java, RawWifiLink::class.java, NetworkSecuritySnapshot::class.java)
            .flatMap { type -> type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) } }
            .forEach { field ->
                assertFalse("${field.declaringClass.simpleName}.${field.name}", field.type == String::class.java)
            }
    }

    private companion object {
        const val PSK = 2
        const val OPEN = 0
        const val WIFI = "wifi"
        const val OTHER_WIFI = "other wifi"
        const val CELLULAR = "cellular"
        val SECURITY_TYPES = WifiInfoMapper.SECURITY_TYPES
    }
}
