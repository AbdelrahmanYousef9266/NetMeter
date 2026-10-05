package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.network.ConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.DeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.RawDefaultNetwork
import com.teckflame.netmeter.core.data.source.network.RawLinkProperties
import com.teckflame.netmeter.core.data.source.network.RawWifiInfo
import com.teckflame.netmeter.core.data.source.network.WifiDataSource
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.Transport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The repository maps each data source's raw values to domain values and passes "none" through. */
class DefaultNetworkRepositoryTest {
    private val rawNetwork = MutableStateFlow<RawDefaultNetwork?>(null)
    private val rawWifi = MutableStateFlow<RawWifiInfo?>(null)
    private val airplaneMode = MutableStateFlow(false)

    private fun repository(dispatcher: CoroutineDispatcher) = DefaultNetworkRepository(
        connectivityDataSource = object : ConnectivityDataSource {
            override fun defaultNetwork(): Flow<RawDefaultNetwork?> = rawNetwork
        },
        wifiDataSource = object : WifiDataSource {
            override fun wifiConnection(): Flow<RawWifiInfo?> = rawWifi
        },
        deviceStateDataSource = object : DeviceStateDataSource {
            override fun airplaneMode(): Flow<Boolean> = airplaneMode
        },
        ioDispatcher = dispatcher,
    )

    @Test
    fun noNetworkAndNoWifiPassThroughAsNull() = runTest {
        val repository = repository(StandardTestDispatcher(testScheduler))

        assertNull(repository.defaultNetwork().first())
        assertNull(repository.wifiConnection().first())
        assertEquals(false, repository.airplaneMode().first())
    }

    @Test
    fun rawValuesAreMappedToDomain() = runTest {
        val repository = repository(StandardTestDispatcher(testScheduler))
        rawNetwork.value = RawDefaultNetwork(
            transports = setOf(1),
            notMetered = true,
            temporarilyNotMetered = null,
            validated = true,
            notRoaming = true,
            link = RawLinkProperties("wlan0", emptyList(), emptyList(), false, null, 1500, null, 0),
        )
        rawWifi.value = RawWifiInfo(-58, 3, 4, 5180, 866, 866, 780, 6, 4)
        airplaneMode.value = true

        assertEquals(setOf(Transport.WIFI), repository.defaultNetwork().first()?.transports)
        assertEquals(Fact.Known(-58), repository.wifiConnection().first()?.rssiDbm)
        assertEquals(true, repository.airplaneMode().first())
    }
}
