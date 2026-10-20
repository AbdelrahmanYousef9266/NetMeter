package com.teckflame.netmeter.feature.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.95 step 7 (TC-V095-009; W-V02-001 TC-V02-014, W-V06-001 the Network-screen link): the Network screen on Wi-Fi
 * (every section, the network name explanation, "Open Network Security"), on mobile data, and with no connection.
 * Test data only (documentation addresses). [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class NetworkScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private fun connected(type: ConnectionType, vararg transports: Transport, wifi: Fact<WifiConnection>? = null) =
        NetworkStatus.Connected(type = type, network = NetworkTestData.network(*transports), wifi = wifi).toUiState()

    @Test
    fun screenshots() {
        val wifi = connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi()))
        val mobile = connected(ConnectionType.CELLULAR, Transport.CELLULAR)
        screenshots.capture(
            "network",
            listOf(
                Shot("wifi") { NetworkScreen(wifi, onNavigateUp = {}, onRetry = {}, onOpenWifiSettings = {}) },
                Shot("mobile") { NetworkScreen(mobile, onNavigateUp = {}, onRetry = {}, onOpenWifiSettings = {}) },
                Shot("disconnected") {
                    NetworkScreen(
                        NetworkUiState.Disconnected(airplaneModeOn = true),
                        onNavigateUp = {},
                        onRetry = {},
                        onOpenWifiSettings = {},
                    )
                },
            ),
        )
    }
}
