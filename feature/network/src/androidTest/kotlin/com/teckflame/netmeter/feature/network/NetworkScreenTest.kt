package com.teckflame.netmeter.feature.network

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.NetworkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** TC-V02-006: the Network screen renders every state with the approved copy (UI-SCR-010). */
@RunWith(AndroidJUnit4::class)
class NetworkScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var wifiSettingsOpened = 0
    private var retries = 0
    private var networkSecurityOpened = 0

    private fun setContent(uiState: NetworkUiState) {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                NetworkScreen(
                    uiState = uiState,
                    onNavigateUp = {},
                    onRetry = { retries++ },
                    onOpenWifiSettings = { wifiSettingsOpened++ },
                    onOpenNetworkSecurity = { networkSecurityOpened++ },
                )
            }
        }
    }

    private fun connected(type: ConnectionType, vararg transports: Transport, wifi: Fact<WifiConnection>? = null) =
        NetworkStatus.Connected(type = type, network = NetworkTestData.network(*transports), wifi = wifi).toUiState()

    /** A row is one TalkBack item, "label, value". Scrolls to it first: rows are lazy list items. */
    private fun assertRow(description: String) {
        composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasContentDescription(description))
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
    }

    private fun assertText(text: String) {
        composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun wifiShowsEverySectionAndValue() {
        setContent(connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi())))

        composeRule.onNodeWithText("Network").assertIsDisplayed()
        listOf("Connection", "Wi-Fi", "Addresses", "DNS", "Link").forEach(::assertText)
        assertRow("Connection, Wi-Fi")
        assertRow("Internet access, Verified by Android")
        assertRow("Metered, No")
        assertRow("VPN, Not active")
        assertRow("Signal, Good (−58 dBm)")
        assertRow("Frequency, 5 GHz (5180 MHz)")
        assertRow("Link speed, Send 866 Mbps, receive 780 Mbps")
        assertRow("Wi-Fi standard, Wi-Fi 6 (802.11ax)")
        assertRow("Security, WPA3-Personal")
        assertRow("Network name, Not shown")
        assertRow("IP address, 192.0.2.20/24")
        assertRow("IP address, 2001:db8::20/64")
        assertRow("DNS servers, 192.0.2.1")
        assertRow("Private DNS, In use (automatic)")
        assertRow("Interface, wlan0")
        assertRow("MTU, 1500")
        assertRow("Proxy, None")
    }

    @Test
    fun networkNameIsExplainedWithWifiSettingsButton() {
        setContent(connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi())))

        assertText(
            "Android shares the Wi-Fi network name only with apps that have location access. " +
                "NetLucid doesn't ask for location.",
        )
        assertText("Open Wi-Fi settings")
        composeRule.onNodeWithText("Open Wi-Fi settings").performClick()

        assertEquals(1, wifiSettingsOpened)
    }

    /** TC-V06-007 (V0.6 plan §7): the Wi-Fi section links to Network Security, also when its details are hidden. */
    @Test
    fun wifiSectionLinksToNetworkSecurity() {
        setContent(connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(NetworkTestData.wifi())))

        assertText("Open Network Security")
        composeRule.onNodeWithText("Open Network Security").performClick()

        assertEquals(1, networkSecurityOpened)
    }

    @Test
    fun mobileDataShowsRoamingAndNoWifiSection() {
        setContent(connected(ConnectionType.CELLULAR, Transport.CELLULAR))

        assertRow("Connection, Mobile data")
        assertRow("Roaming, No")
        composeRule.onNodeWithText("Wi-Fi").assertDoesNotExist()
        composeRule.onNodeWithText("Open Wi-Fi settings").assertDoesNotExist()
        composeRule.onNodeWithText("Open Network Security").assertDoesNotExist()
    }

    @Test
    fun vpnShowsNoteAndUnavailableWifiDetails() {
        val notProvided = Fact.Unavailable(UnavailableReason.NotProvided)
        setContent(connected(ConnectionType.VPN, Transport.VPN, Transport.WIFI, wifi = notProvided))

        assertRow("Connection, VPN")
        assertRow("VPN, Active")
        assertRow("Wi-Fi details, Not available while a VPN is active on this device.")
        assertText("A VPN is active. The addresses below belong to the VPN connection.")
    }

    @Test
    fun olderAndroidValuesSaySo() {
        val wifi = NetworkTestData.wifi().copy(
            standard = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(30)),
            security = Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)),
        )
        setContent(connected(ConnectionType.WIFI, Transport.WIFI, wifi = Fact.Known(wifi)))

        assertRow("Wi-Fi standard, Not available on Android 10")
        assertRow("Security, Not available on Android 10 and 11")
    }

    @Test
    fun disconnectedWithAirplaneMode() {
        setContent(NetworkUiState.Disconnected(airplaneModeOn = true))

        composeRule.onNodeWithText("No network connection.").assertIsDisplayed()
        composeRule.onNodeWithText("Airplane mode is on.").assertIsDisplayed()
    }

    @Test
    fun disconnectedWithoutAirplaneMode() {
        setContent(NetworkUiState.Disconnected(airplaneModeOn = false))

        composeRule.onNodeWithText("No network connection.").assertIsDisplayed()
        composeRule.onNodeWithText("Airplane mode is on.").assertDoesNotExist()
    }

    @Test
    fun loadingAndErrorStates() {
        var state: NetworkUiState by mutableStateOf(NetworkUiState.Loading)
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                NetworkScreen(uiState = state, onNavigateUp = {}, onRetry = { retries++ }, onOpenWifiSettings = {})
            }
        }
        composeRule.onNodeWithContentDescription("Loading").assertIsDisplayed()

        state = NetworkUiState.Error
        composeRule.onNodeWithText("Couldn't read network information.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()

        assertEquals(1, retries)
    }

    /**
     * UI-SCR-010 wording rules: no scores and no "safe", "secure", "protected", or "risk". Checks every string of
     * the feature, not only what is on screen, because the list composes only visible rows.
     */
    @Test
    fun noJudgementWordsInAnyNetworkString() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val strings = R.string::class.java.fields
            .filter { it.name.startsWith("feature_network_") }
            .map { it.name to context.getString(it.getInt(null)) }
        assertTrue("Strings found: ${strings.size}", strings.size > 50)

        listOf("safe", "secure", "protected", "score", "risk").forEach { word ->
            val offending = strings.filter { (_, text) -> text.contains(word, ignoreCase = true) }
            assertEquals("\"$word\" must not appear", emptyList<Pair<String, String>>(), offending)
        }
    }
}
