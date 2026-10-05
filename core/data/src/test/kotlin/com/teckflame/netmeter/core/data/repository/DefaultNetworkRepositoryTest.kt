package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.network.ConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.DeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.RawDefaultNetwork
import com.teckflame.netmeter.core.data.source.network.RawLinkProperties
import com.teckflame.netmeter.core.data.source.network.RawWifiInfo
import com.teckflame.netmeter.core.data.source.network.WifiDataSource
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.Transport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The repository maps raw values to domain values, and shares one platform registration between all collectors
 * (TC-V02-011, NFR-BATTERY-001): registered when the first collector arrives, released when the last one leaves.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultNetworkRepositoryTest {
    /** A data-source flow that counts registrations the way a `callbackFlow` registers an Android callback. */
    private class CountingSource<T>(private val value: T, private val failure: Throwable? = null) {
        var registrations = 0
        var active = 0

        val flow: Flow<T> = flow {
            registrations++
            active++
            try {
                failure?.let { throw it }
                emit(value)
                awaitCancellation()
            } finally {
                active--
            }
        }
    }

    private val wifiNetwork = RawDefaultNetwork(
        transports = setOf(1),
        notMetered = true,
        temporarilyNotMetered = null,
        validated = true,
        notRoaming = true,
        link = RawLinkProperties("wlan0", emptyList(), emptyList(), false, null, 1500, null, 0),
    )
    private val wifiInfo = RawWifiInfo(-58, 3, 4, 5180, 866, 866, 780, 6, 4)

    private fun TestScope.repository(
        network: CountingSource<RawDefaultNetwork?> = CountingSource(wifiNetwork),
        wifi: CountingSource<RawWifiInfo?> = CountingSource(wifiInfo),
        airplaneMode: CountingSource<Boolean> = CountingSource(false),
        applicationScope: CoroutineScope = backgroundScope,
    ) = DefaultNetworkRepository(
        connectivityDataSource = object : ConnectivityDataSource {
            override fun defaultNetwork(): Flow<RawDefaultNetwork?> = network.flow
        },
        wifiDataSource = object : WifiDataSource {
            override fun wifiConnection(): Flow<RawWifiInfo?> = wifi.flow
        },
        deviceStateDataSource = object : DeviceStateDataSource {
            override fun airplaneMode(): Flow<Boolean> = airplaneMode.flow
        },
        ioDispatcher = StandardTestDispatcher(testScheduler),
        applicationScope = applicationScope,
    )

    @Test
    fun rawValuesAreMappedToDomain() = runTest {
        val repository = repository(airplaneMode = CountingSource(true))

        assertEquals(setOf(Transport.WIFI), repository.defaultNetwork().first()?.transports)
        assertEquals(Fact.Known(-58), repository.wifiConnection().first()?.rssiDbm)
        assertEquals(true, repository.airplaneMode().first())
    }

    @Test
    fun noNetworkAndNoWifiPassThroughAsNull() = runTest {
        val repository = repository(network = CountingSource(null), wifi = CountingSource(null))

        assertNull(repository.defaultNetwork().first())
        assertNull(repository.wifiConnection().first())
    }

    @Test
    fun twoCollectorsShareOneRegistration() = runTest {
        val network = CountingSource<RawDefaultNetwork?>(wifiNetwork)
        val repository = repository(network = network)

        val dashboard = backgroundScope.launch { repository.defaultNetwork().collect {} }
        val networkScreen = backgroundScope.launch { repository.defaultNetwork().collect {} }
        runCurrent()

        assertEquals("One registration for two collectors", 1, network.registrations)
        assertEquals(1, network.active)

        dashboard.cancel()
        runCurrent()
        assertEquals("Kept while one collector remains", 1, network.active)

        networkScreen.cancel()
        runCurrent()
        assertEquals("Released when the last collector leaves", 0, network.active)
        assertEquals(1, network.registrations)
    }

    @Test
    fun newSessionRegistersAgainAndGetsNoStaleValue() = runTest {
        val network = CountingSource<RawDefaultNetwork?>(wifiNetwork)
        val repository = repository(network = network)

        repository.defaultNetwork().first()
        runCurrent()
        assertEquals(0, network.active)

        repository.defaultNetwork().first()
        runCurrent()

        assertEquals("A new session registers again", 2, network.registrations)
    }

    @Test
    fun platformErrorReachesTheCollector() = runTest {
        val network = CountingSource<RawDefaultNetwork?>(wifiNetwork, failure = SecurityException("denied"))
        val repository = repository(network = network)

        val error = runCatching { repository.defaultNetwork().first() }.exceptionOrNull()

        assertTrue("Error delivered to the collector: $error", error is SecurityException)
    }
}
