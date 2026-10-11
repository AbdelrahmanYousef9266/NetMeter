package com.teckflame.netmeter.core.data.source.networksecurity

import com.teckflame.netmeter.core.data.source.network.SilentSourceGuard
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TC-V06-005 JVM part, TC-V06-012 (NFR-BATTERY-001, TC-V03-011): the callbacks are registered only while the source is
 * collected, once for all collectors, and unregistered when the last collector leaves; the source never stays silent.
 */
class DefaultNetworkSecuritySourceTest {
    private class FakePlatform : NetworkSecurityPlatform {
        var hasDefault = true
        var registrations = 0
        var unregistrations = 0
        var events: NetworkSecurityEvents? = null

        val active: Int get() = registrations - unregistrations

        override fun hasDefaultNetwork() = hasDefault

        override fun defaultProxySet() = false

        override fun register(events: NetworkSecurityEvents): () -> Unit {
            registrations++
            this.events = events
            return {
                unregistrations++
                this.events = null
            }
        }
    }

    private val platform = FakePlatform()

    @Test
    fun registersWhileCollectedAndUnregistersOnCancel() = runTest(UnconfinedTestDispatcher()) {
        val source = DefaultNetworkSecuritySource(platform, testDispatcher(), backgroundScope)
        val flow = source.snapshots()
        assertEquals("nothing is registered until collected", 0, platform.registrations)

        val first = launch { flow.collect {} }
        val second = launch { flow.collect {} }
        assertEquals("one registration for all collectors", 1, platform.active)

        first.cancel()
        assertEquals(1, platform.active)
        second.cancel()
        assertEquals("unregistered when the last collector leaves", 0, platform.active)
        assertEquals(1, platform.unregistrations)
    }

    @Test
    fun forwardsTheCallbacks() = runTest(UnconfinedTestDispatcher()) {
        val source = DefaultNetworkSecuritySource(platform, testDispatcher(), backgroundScope)
        val seen = mutableListOf<NetworkSecuritySnapshot>()
        val job = launch { source.snapshots().collect { seen += it } }
        val events = requireNotNull(platform.events)
        events.onDefaultNetwork("cellular", isWifi = false)
        events.onDefaultNetwork("cellular", isWifi = false) // unchanged: not emitted again
        val caps = RawWifiCapabilities(securityType = 0, validated = false, captivePortal = true)
        events.onWifiCapabilities("wifi", caps)
        events.onWifiLinkProperties("wifi", RawWifiLink(false, false, false))
        job.cancel()

        assertEquals(
            listOf(NetworkSecurityTransport.OTHER, NetworkSecurityTransport.WIFI),
            seen.map { it.transport },
        )
        assertEquals(true, seen.last().captivePortal)
    }

    @Test
    fun saysNoNetworkUpFront() = runTest(UnconfinedTestDispatcher()) {
        platform.hasDefault = false
        val source = DefaultNetworkSecuritySource(platform, testDispatcher(), backgroundScope)
        assertEquals(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE), source.snapshots().first())
        assertEquals(0, platform.active)
    }

    @Test
    fun neverStaysSilentWhenTheNetworkGoesAwayDuringRegistration() = runTest(UnconfinedTestDispatcher()) {
        // A default network exists at the start, then disappears before any callback (RISK-032).
        val source = DefaultNetworkSecuritySource(platform, testDispatcher(), backgroundScope)
        val seen = mutableListOf<NetworkSecuritySnapshot>()
        val job = launch { source.snapshots().collect { seen += it } }
        platform.hasDefault = false
        advanceTimeBy(SilentSourceGuard.REGISTRATION_SETTLE_MILLIS + 1)
        job.cancel()
        assertEquals(listOf(NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE)), seen)
    }

    private fun TestScope.testDispatcher() = UnconfinedTestDispatcher(testScheduler)
}
