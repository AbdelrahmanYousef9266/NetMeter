package com.teckflame.netmeter.core.data.network

import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultNetworkRepository
import com.teckflame.netmeter.core.data.source.network.AndroidConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidDeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidWifiDataSource
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Marks tests that change the device's radios. They must never run on a physical phone (V0.2 Plan, step 9).
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class EmulatorOnly

/**
 * TC-V02-013 (FR-NET-006): real network transitions on a CI emulator, through the real data sources, repository,
 * and use case. Radios are switched with shell commands through `UiAutomation`.
 *
 * Two guards, both required: the instrumentation argument `runTransitionTests=true` (set only by the CI workflow
 * on scheduled and manual runs) and an emulator build. On a phone, or without the argument, every test is
 * skipped (JUnit assumption), so running `connectedDebugAndroidTest` on the phone never toggles its radios.
 */
@EmulatorOnly
@RunWith(AndroidJUnit4::class)
class NetworkTransitionTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var useCase: ObserveNetworkStatusUseCase

    @Before
    fun onlyOnRequestedEmulatorRuns() {
        val requested = InstrumentationRegistry.getArguments().getString(RUN_ARGUMENT) == "true"
        assumeTrue("Runs only with the instrumentation argument $RUN_ARGUMENT=true", requested)
        assumeTrue("Never runs on a physical device", isEmulator())

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        useCase = ObserveNetworkStatusUseCase(
            DefaultNetworkRepository(
                connectivityDataSource = AndroidConnectivityDataSource(context),
                wifiDataSource = AndroidWifiDataSource(context),
                deviceStateDataSource = AndroidDeviceStateDataSource(context),
                ioDispatcher = Dispatchers.IO,
                applicationScope = scope,
            ),
        )
    }

    /** Restores every radio, whatever the test did. Runs only if the guards above passed. */
    @After
    fun restoreRadios() {
        if (::useCase.isInitialized) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) shell("cmd connectivity airplane-mode disable")
            shell("svc wifi enable")
            shell("svc data enable")
        }
        scope.cancel()
    }

    @Test
    fun wifiToMobileAndBack(): Unit = runBlocking {
        val start = awaitStatus { it.isConnected() }
        assumeTrue("Needs Wi-Fi as the starting connection: $start", start.type() == ConnectionType.WIFI)

        shell("svc wifi disable")
        val withoutWifi = awaitStatus { it.type() != ConnectionType.WIFI }

        shell("svc wifi enable")
        awaitStatus { it.type() == ConnectionType.WIFI }

        // Without Wi-Fi the emulator falls back to mobile data, or has no connection if it has none.
        assertTrue(
            "Mobile data or no connection without Wi-Fi: $withoutWifi",
            withoutWifi.type() == ConnectionType.CELLULAR || withoutWifi is NetworkStatus.Disconnected,
        )
    }

    @Test
    fun noConnectionWithWifiAndMobileDataOff(): Unit = runBlocking {
        shell("svc wifi disable")
        shell("svc data disable")
        awaitStatus { it == NetworkStatus.Disconnected(airplaneModeOn = false) }

        shell("svc data enable")
        shell("svc wifi enable")
        awaitStatus { it.isConnected() }
    }

    @Test
    fun airplaneModeAndBack(): Unit = runBlocking {
        assumeTrue("cmd connectivity airplane-mode needs Android 11+", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        awaitStatus { it.isConnected() }

        shell("cmd connectivity airplane-mode enable")
        // Airplane mode turns off mobile data; Wi-Fi may come back if it was remembered as on.
        awaitStatus { it == NetworkStatus.Disconnected(airplaneModeOn = true) || it.type() == ConnectionType.WIFI }

        shell("cmd connectivity airplane-mode disable")
        awaitStatus { it.isConnected() }
    }

    private suspend fun awaitStatus(predicate: (NetworkStatus) -> Boolean): NetworkStatus =
        withTimeout(TIMEOUT_MILLIS) { useCase().first(predicate) }

    private fun NetworkStatus.isConnected() = this is NetworkStatus.Connected

    private fun NetworkStatus.type(): ConnectionType? = (this as? NetworkStatus.Connected)?.type

    private fun shell(command: String): String {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

    /** Emulator system images report the goldfish or ranchu virtual hardware. */
    private fun isEmulator(): Boolean = Build.HARDWARE in setOf("ranchu", "goldfish")

    private companion object {
        const val RUN_ARGUMENT = "runTransitionTests"
        const val TIMEOUT_MILLIS = 30_000L
    }
}
