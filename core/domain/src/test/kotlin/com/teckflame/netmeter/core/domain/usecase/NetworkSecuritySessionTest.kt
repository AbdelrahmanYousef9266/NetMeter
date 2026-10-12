package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TC-V06-007 domain part (FR-DASH-005, OD-059): the dashboard's last check comes only from the screen's own
 * collection; reading it never reads Android.
 */
class NetworkSecuritySessionTest {
    private val source = FakeNetworkSecuritySource()
    private val session =
        NetworkSecuritySession(ObserveNetworkSecurityUseCase(source, FakeClock(), TestFindingRules.network))

    @Test
    fun latestIsNullUntilTheScreenCollects() = runTest(UnconfinedTestDispatcher()) {
        source.send(NetworkSecurityTestData.openWifi)
        val dashboard = launch { session.latest.collect {} }
        assertNull(session.latest.value)
        assertEquals("the dashboard reads no network data", 0, source.subscribers.value)
        dashboard.cancel()
    }

    @Test
    fun latestFollowsTheScreensChecksAndStaysAfterwards() = runTest(UnconfinedTestDispatcher()) {
        val screen = launch { session.checks().collect {} }
        source.send(NetworkSecurityTestData.openWifi)
        assertEquals(listOf("NS-01"), session.latest.value?.findings?.map { it.ruleId })
        source.send(NetworkSecurityTestData.homeWifi)
        assertEquals(NetworkSecurityTestData.homeWifi, session.latest.value?.snapshot)

        screen.cancel()
        assertEquals("collection stopped", 0, source.subscribers.value)
        assertEquals(
            "the last check stays for the dashboard",
            NetworkSecurityTestData.homeWifi,
            session.latest.value?.snapshot,
        )
    }
}
