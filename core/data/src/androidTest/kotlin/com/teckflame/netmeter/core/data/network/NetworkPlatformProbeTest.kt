package com.teckflame.netmeter.core.data.network

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultNetworkRepository
import com.teckflame.netmeter.core.data.source.network.AndroidConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidDeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidWifiDataSource
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.2 build step 4 platform probe (RISK-012, RISK-020, RISK-022). Reads the real platform through the real data
 * sources and logs what Android reports, under the logcat tag [TAG], so the values can be compared with Android's
 * own settings screens on the device. Network values are DC-2 data: they are written only to the device's own
 * logcat by this test APK, never by the app.
 *
 * The assertions are deliberately loose (the device may be on any network): a status arrives in time, and a
 * connected network reports at least one address.
 */
@RunWith(AndroidJUnit4::class)
class NetworkPlatformProbeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = DefaultNetworkRepository(
        connectivityDataSource = AndroidConnectivityDataSource(context),
        wifiDataSource = AndroidWifiDataSource(context),
        deviceStateDataSource = AndroidDeviceStateDataSource(context),
        ioDispatcher = Dispatchers.IO,
        applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )

    // Explicit Unit: JUnit 4 requires void test methods. Without it, the expression body takes the type of the
    // block's last expression (Log.i returns Int) and the runner rejects the class as invalid.
    @Test
    fun reportsTheCurrentNetworkState(): Unit = runBlocking {
        Log.i(TAG, "Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        Log.i(TAG, "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")

        val status = withTimeout(TIMEOUT_MILLIS) { ObserveNetworkStatusUseCase(repository)().first() }
        Log.i(TAG, "Airplane mode: ${withTimeout(TIMEOUT_MILLIS) { repository.airplaneMode().first() }}")

        when (status) {
            is NetworkStatus.Disconnected -> Log.i(TAG, "Status: no default network, $status")

            is NetworkStatus.Connected -> {
                val network = status.network
                Log.i(TAG, "Connection type: ${status.type}; transports: ${network.transports}")
                Log.i(TAG, "Metered: ${network.isMetered}; temporarily unmetered: ${network.isTemporarilyUnmetered}")
                Log.i(TAG, "Internet verified: ${network.isValidated}; roaming: ${network.isRoaming}")
                Log.i(TAG, "Interface: ${network.link.interfaceName}; MTU: ${network.link.mtu}")
                network.link.addresses.forEach {
                    Log.i(
                        TAG,
                        "Address: ${it.address}/${it.prefixLength} (${it.family})",
                    )
                }
                Log.i(TAG, "DNS servers: ${network.link.dnsServers}")
                Log.i(TAG, "Private DNS: ${network.link.privateDns}; HTTP proxy: ${network.link.httpProxy}")
                Log.i(TAG, "Wi-Fi: ${status.wifi}")
                assertTrue("A connected network reports at least one address", network.link.addresses.isNotEmpty())
            }
        }
    }

    private companion object {
        const val TAG = "NetMeterProbe"
        const val TIMEOUT_MILLIS = 10_000L
    }
}
