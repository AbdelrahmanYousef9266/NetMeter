package com.teckflame.netmeter.core.data.network

import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultNetworkRepository
import com.teckflame.netmeter.core.data.source.network.AndroidConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidDeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidWifiDataSource
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.repository.NetworkRepository
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentHashMap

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
    private lateinit var repository: NetworkRepository
    private lateinit var useCase: ObserveNetworkStatusUseCase

    @Before
    fun onlyOnRequestedEmulatorRuns() {
        val requested = InstrumentationRegistry.getArguments().getString(RUN_ARGUMENT) == "true"
        assumeTrue("Runs only with the instrumentation argument $RUN_ARGUMENT=true", requested)
        assumeTrue("Never runs on a physical device", isEmulator())

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        repository = DefaultNetworkRepository(
            connectivityDataSource = AndroidConnectivityDataSource(context),
            wifiDataSource = AndroidWifiDataSource(context),
            deviceStateDataSource = AndroidDeviceStateDataSource(context),
            ioDispatcher = Dispatchers.IO,
            applicationScope = scope,
        )
        useCase = ObserveNetworkStatusUseCase(repository)
    }

    /** Restores every radio, whatever the test did. Runs only if the guards above passed. */
    @After
    fun restoreRadios() {
        if (::useCase.isInitialized) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) shell("cmd connectivity airplane-mode disable")
            shell("svc wifi enable")
            shell("svc data enable")
        }
        // V0.7 step 10d: wait until the shared flows' callbacks are unregistered. `cancel()` alone returned while a
        // network request of this process was still registered, and the next test class (NetworkSecuritySourceTest)
        // counted it in its baseline (CI API 33, 2026-10-12).
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
    }

    // Assumptions are checked outside runBlocking: thrown inside it, the API 29 run on ea22d97 reported a failed
    // assumption as a test failure instead of a skipped test.
    @Test
    fun wifiToMobileAndBack() {
        val start = runBlocking { awaitStatus("start") { it.isConnected() } }
        assumeTrue("Needs Wi-Fi as the starting connection: $start", start.type() == ConnectionType.WIFI)

        val withoutWifi = runBlocking {
            shell("svc wifi disable")
            val status = awaitStatus("Wi-Fi off") { it.type() != ConnectionType.WIFI }

            shell("svc wifi enable")
            awaitStatus("Wi-Fi on again") { it.type() == ConnectionType.WIFI }
            status
        }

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
        awaitStatus("Wi-Fi and mobile data off") { it == NetworkStatus.Disconnected(airplaneModeOn = false) }

        shell("svc data enable")
        shell("svc wifi enable")
        awaitStatus("Wi-Fi and mobile data on again") { it.isConnected() }
    }

    @Test
    fun airplaneModeAndBack() {
        assumeTrue("cmd connectivity airplane-mode needs Android 11+", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        runBlocking {
            awaitStatus("start") { it.isConnected() }

            shell("cmd connectivity airplane-mode enable")
            // Airplane mode turns off mobile data; Wi-Fi may come back if it was remembered as on.
            awaitStatus("airplane mode on") {
                it == NetworkStatus.Disconnected(airplaneModeOn = true) || it.type() == ConnectionType.WIFI
            }

            shell("cmd connectivity airplane-mode disable")
            awaitStatus("airplane mode off") { it.isConnected() }
        }
    }

    /**
     * Starts a new collection, as a screen opening would, and waits for a status matching [predicate]. Every status
     * and every value of the three repository flows is logged (tag [TAG]), so a timeout says which flow was silent.
     * The repository flows are shared, so watching them adds no Android registration.
     */
    private suspend fun awaitStatus(step: String, predicate: (NetworkStatus) -> Boolean): NetworkStatus =
        coroutineScope {
            val lastValues = ConcurrentHashMap<String, String>()
            val sources = launch {
                watch(step, DEFAULT_NETWORK, repository.defaultNetwork(), lastValues)
                watch(step, WIFI_CONNECTION, repository.wifiConnection(), lastValues)
                watch(step, AIRPLANE_MODE, repository.airplaneMode(), lastValues)
            }
            var statuses = 0
            var lastStatus: NetworkStatus? = null
            val match = withTimeoutOrNull(TIMEOUT_MILLIS) {
                useCase()
                    .onEach { status ->
                        statuses++
                        lastStatus = status
                        Log.i(TAG, "$step: status #$statuses $status")
                    }
                    .first(predicate)
            }
            sources.cancel()
            match ?: throw AssertionError(
                "$step: no matching status within $TIMEOUT_MILLIS ms. Statuses emitted: $statuses, last: " +
                    "${lastStatus ?: "none"}. Last value per flow (SILENT = never emitted): " +
                    listOf(DEFAULT_NETWORK, WIFI_CONNECTION, AIRPLANE_MODE)
                        .joinToString { "$it=${lastValues[it] ?: "SILENT"}" },
            )
        }

    private fun <T> CoroutineScope.watch(step: String, name: String, flow: Flow<T>, last: MutableMap<String, String>) {
        launch {
            flow.collect { value ->
                last[name] = value.toString()
                Log.i(TAG, "$step: $name = $value")
            }
        }
    }

    private fun NetworkStatus.isConnected() = this is NetworkStatus.Connected

    private fun NetworkStatus.type(): ConnectionType? = (this as? NetworkStatus.Connected)?.type

    private fun shell(command: String): String {
        Log.i(TAG, "shell: $command")
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

    /** Emulator system images report the goldfish or ranchu virtual hardware. */
    private fun isEmulator(): Boolean = Build.HARDWARE in setOf("ranchu", "goldfish")

    private companion object {
        const val RUN_ARGUMENT = "runTransitionTests"
        const val TIMEOUT_MILLIS = 30_000L
        const val TAG = "NetworkTransitionTest"
        const val DEFAULT_NETWORK = "defaultNetwork"
        const val WIFI_CONNECTION = "wifiConnection"
        const val AIRPLANE_MODE = "airplaneMode"
    }
}
