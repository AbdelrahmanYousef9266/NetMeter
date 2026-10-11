package com.teckflame.netmeter.core.domain.model.networksecurity

import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus.IN_USE_AUTOMATIC
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus.IN_USE_PROVIDER_SET
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus.NOT_AVAILABLE
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus.NOT_IN_USE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * TC-V06-003 (FR-NETSEC-002, OD-065): Private DNS from the two public `LinkProperties` signals only. The table is the
 * decision; the probe P20 rows show the states it was measured in.
 */
class PrivateDnsStatusTest {
    @Test
    fun mappingTable() {
        val table = listOf(
            // active, server name set -> status
            Triple(true, true, IN_USE_PROVIDER_SET), // P20 "hostname": active, name set
            Triple(true, false, IN_USE_AUTOMATIC), // automatic on a network that offers DNS over TLS
            Triple(false, false, NOT_IN_USE), // P20 "off" and "automatic" (no DoT): the same signals
            Triple(false, true, NOT_IN_USE), // a name without use is not "in use"
        )
        table.forEach { (active, nameSet, expected) ->
            assertEquals("active=$active nameSet=$nameSet", expected, PrivateDnsStatus.fromSignals(active, nameSet))
        }
    }

    @Test
    fun missingLinkPropertiesAreNotAvailable() {
        assertEquals(NOT_AVAILABLE, PrivateDnsStatus.fromSignals(null, null))
        assertEquals(NOT_AVAILABLE, PrivateDnsStatus.fromSignals(true, null))
        assertEquals(NOT_AVAILABLE, PrivateDnsStatus.fromSignals(null, true))
    }

    @Test
    fun noValueNamesTheUsersSetting() {
        // OD-065: Off and Automatic cannot be told apart, so no status is called OFF or AUTOMATIC as a mode.
        val names = PrivateDnsStatus.entries.map { it.name }
        assertFalse(names.any { it == "OFF" || it == "AUTOMATIC" || it == "HOSTNAME" })
    }

    @Test
    fun snapshotWithoutWifiHasNoWifiFacts() {
        val mobile = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.OTHER)
        assertEquals(NOT_AVAILABLE, mobile.privateDns)
        assertFalse(mobile.captivePortal || mobile.proxySet || mobile.validated)
    }

    @Test(expected = IllegalArgumentException::class)
    fun withoutWifiRefusesWifi() {
        NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.WIFI)
    }
}
