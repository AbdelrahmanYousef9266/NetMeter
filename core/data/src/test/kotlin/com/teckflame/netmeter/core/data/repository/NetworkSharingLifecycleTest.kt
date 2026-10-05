package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.network.ConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.DeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.RawDefaultNetwork
import com.teckflame.netmeter.core.data.source.network.RawLinkProperties
import com.teckflame.netmeter.core.data.source.network.RawWifiInfo
import com.teckflame.netmeter.core.data.source.network.WifiDataSource
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TC-V02-011, NFR-BATTERY-001, end to end on the JVM: the dashboard and the Network screen each hold the network
 * status the way their ViewModels do (`stateIn` with `WhileSubscribed(5_000)`), over one shared repository.
 * Navigating from the dashboard to the Network screen keeps a single registration, and the callbacks are released
 * exactly 5 s after the last screen stops collecting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkSharingLifecycleTest {
    private var registrations = 0
    private var active = 0

    /** Counts registrations like the Android data sources do with their callbacks. */
    private fun <T> counting(value: T): Flow<T> = flow {
        registrations++
        active++
        try {
            emit(value)
            awaitCancellation()
        } finally {
            active--
        }
    }

    private fun TestScope.repository() = DefaultNetworkRepository(
        connectivityDataSource = object : ConnectivityDataSource {
            override fun defaultNetwork(): Flow<RawDefaultNetwork?> = counting(
                RawDefaultNetwork(
                    transports = setOf(1),
                    notMetered = true,
                    temporarilyNotMetered = null,
                    validated = true,
                    notRoaming = true,
                    link = RawLinkProperties("wlan0", emptyList(), emptyList(), false, null, 1500, null, 0),
                ),
            )
        },
        wifiDataSource = object : WifiDataSource {
            override fun wifiConnection(): Flow<RawWifiInfo?> = counting(null)
        },
        deviceStateDataSource = object : DeviceStateDataSource {
            override fun airplaneMode(): Flow<Boolean> = counting(false)
        },
        ioDispatcher = StandardTestDispatcher(testScheduler),
        applicationScope = backgroundScope,
    )

    /** What a ViewModel holds: the use case's status, shared while collected plus 5 s. */
    private fun TestScope.viewModelState(useCase: ObserveNetworkStatusUseCase): StateFlow<NetworkStatus?> =
        useCase().stateIn(backgroundScope, SharingStarted.WhileSubscribed(VIEW_MODEL_TIMEOUT_MILLIS), null)

    @Test
    fun dashboardAndNetworkScreenShareOneRegistrationReleasedFiveSecondsAfterTheLast() = runTest {
        val useCase = ObserveNetworkStatusUseCase(repository())
        val dashboard = viewModelState(useCase)
        val networkScreen = viewModelState(useCase)

        // Dashboard visible: three callbacks (default network, Wi-Fi, airplane mode).
        val dashboardUi = backgroundScope.launch { dashboard.collect {} }
        runCurrent()
        assertEquals(3, registrations)

        // Open the Network screen: the dashboard stops collecting, the Network screen starts. No new registration.
        dashboardUi.cancel()
        val networkUi = backgroundScope.launch { networkScreen.collect {} }
        runCurrent()
        advanceTimeBy(VIEW_MODEL_TIMEOUT_MILLIS + 1)
        runCurrent()
        assertEquals("Shared: still the first three registrations", 3, registrations)
        assertEquals(3, active)

        // Home: the Network screen stops collecting. Released after 5 s, not before.
        networkUi.cancel()
        advanceTimeBy(VIEW_MODEL_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertEquals("Kept within the 5 s window", 3, active)

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Released 5 s after the last screen stopped", 0, active)
    }

    private companion object {
        /** Same as the ViewModels' STOP_TIMEOUT_MILLIS. */
        const val VIEW_MODEL_TIMEOUT_MILLIS = 5_000L
    }
}
