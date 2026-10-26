package com.teckflame.netmeter.feature.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshot of the Network screen on Wi-Fi (`store-08-network`, API 37,
 * light, 100 %). `NetworkTestData`: documentation addresses only (192.0.2.20, 2001:db8::20, DNS 192.0.2.1); no
 * network name, BSSID, or MAC exists in the data. [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun storeScreenshots() {
        val wifi = NetworkStatus.Connected(
            type = ConnectionType.WIFI,
            network = NetworkTestData.network(Transport.WIFI),
            wifi = Fact.Known(NetworkTestData.wifi()),
        ).toUiState()
        screenshots.captureStore(
            listOf(
                Shot("store-08-network", scroll = false, dialog = false) {
                    NetworkScreen(wifi, onNavigateUp = {}, onRetry = {}, onOpenWifiSettings = {})
                },
            ),
        )
    }
}
