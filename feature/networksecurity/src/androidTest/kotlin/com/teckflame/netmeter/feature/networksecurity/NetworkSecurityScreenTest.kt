package com.teckflame.netmeter.feature.networksecurity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.feature.networksecurity.NetworkSecurityFixtures.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V06-006 (UI-SCR-050, UI/UX spec §3e): every security type's label and the OD-065 Private DNS wording on screen,
 * the facts as one TalkBack item each, no proxy host anywhere, the "What NetLucid checks" lines, every finding with
 * its V0.5 sections and at least one action, and the not-on-Wi-Fi, no-network, loading, and error states. Scrolls to
 * each node before asserting it.
 */
@RunWith(AndroidJUnit4::class)
class NetworkSecurityScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var uiState by mutableStateOf(state(NetworkSecurityFixtures.home))
    private val toggled = mutableListOf<String>()
    private val opened = mutableListOf<UserAction>()
    private var networkOpened = 0
    private var retries = 0
    private var limitsToggled = 0

    private fun setContent() {
        composeRule.setContent {
            NetMeterTheme {
                NetworkSecurityScreen(
                    uiState = uiState,
                    actions = NetworkSecurityActions(
                        onRetry = { retries++ },
                        onToggleLimits = { limitsToggled++ },
                        onToggleFinding = { toggled += it },
                        onAction = { opened += it },
                        onOpenNetwork = { networkOpened++ },
                    ),
                )
            }
        }
    }

    /** A fact is one TalkBack item: "label, value". */
    private fun assertFact(description: String) {
        composeRule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    private fun assertText(text: String) {
        composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeWifiShowsTheFactsAndNoFindings() {
        setContent()

        assertText("The Wi-Fi network you're connected to")
        assertFact("Security type, WPA/WPA2-Personal (password)")
        assertFact("Internet access, Verified by Android")
        assertFact("Sign-in, No sign-in needed")
        assertFact("Private DNS, Not in use on this network")
        assertFact("Proxy, Not set")
        assertText("No findings from the checks NetLucid can perform.")
        // V0.95 step 8 (RISK-054 option B): directly under it.
        assertText(
            "No findings doesn't mean nothing is wrong. NetLucid checks how this network is set up, not who is on it.",
        )
        composeRule.onNodeWithText("See it on the Network screen").assertDoesNotExist()
        composeRule.onNodeWithText("For your information").assertDoesNotExist()
    }

    @Test
    fun everySecurityTypeHasItsLabel() {
        setContent()
        NetworkSecurityFixtures.typeLabels.forEach { (type, label) ->
            uiState = state(NetworkSecurityFixtures.home.copy(securityType = Fact.Known(type)))
            assertFact("Security type, $label")
        }
        uiState = state(NetworkSecurityFixtures.olderAndroid)
        assertFact(
            "Security type, Not available on this device, On Android 10 and 11, apps can only read the security " +
                "type with location access, which NetLucid doesn't ask for.",
        )
        uiState = state(NetworkSecurityFixtures.unknownType)
        assertFact("Security type, Android didn't report it")
        composeRule.onAllNodesWithText("WPA2", substring = false).fetchSemanticsNodes().let {
            assertTrue("never \"WPA2\" alone (OD-064)", it.isEmpty())
        }
    }

    @Test
    fun privateDnsFollowsOd065() {
        setContent()
        NetworkSecurityFixtures.privateDnsLabels.forEach { (status, label) ->
            uiState = state(NetworkSecurityFixtures.home.copy(privateDns = status))
            assertFact("Private DNS, $label")
        }
    }

    @Test
    fun proxySetLinksToTheNetworkScreenAndShowsNoHost() {
        uiState = state(NetworkSecurityFixtures.home.copy(proxySet = true))
        setContent()

        assertFact("Proxy, Set")
        assertText("See it on the Network screen")
        composeRule.onNodeWithText("See it on the Network screen").performClick()
        assertEquals(1, networkOpened)

        // No host, address, or port on this screen (step 6 review decision): no text has one. A port counts only after
        // a host (V0.96 step 4 fix: a bare ":50" also matched the time in "Checked 3:50 AM").
        val hostLike = Regex(
            listOf(
                """\b\d{1,3}(\.\d{1,3}){3}(:\d{1,5})?\b""", // IPv4, optionally with a port
                """\b[a-z][a-z0-9-]*(\.[a-z0-9-]+)*:\d{1,5}\b""", // a host name with a port ("localhost:8080")
                """\b[a-z0-9-]+(\.[a-z0-9-]+)+\.[a-z]{2,}\b""", // a dotted host name
                """[0-9a-f]*::[0-9a-f:]*[0-9a-f]|\b([0-9a-f]{1,4}:){7}[0-9a-f]{1,4}\b""", // IPv6
            ).joinToString("|"),
            RegexOption.IGNORE_CASE,
        )
        listOf("192.0.2.1", "192.0.2.1:8080", "localhost:3128", "proxy.example.com", "2001:db8::1").forEach {
            assertTrue("the pattern finds \"$it\"", hostLike.containsMatchIn("Proxy $it"))
        }
        listOf("Checked 3:50 AM", "Checked 15:50", "Checked 3:50:12 PM").forEach {
            assertTrue("the pattern skips \"$it\"", !hostLike.containsMatchIn(it))
        }
        val texts = composeRule.onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        assertTrue("texts found: ${texts.size}", texts.size > 10)
        texts.forEach { assertTrue("no host in \"$it\"", !hostLike.containsMatchIn(it)) }
    }

    @Test
    fun whatNetMeterChecksHasThisScreensLines() {
        setContent()

        composeRule.onNode(hasText("What NetLucid checks") and isHeading()).performScrollTo().assertIsDisplayed()
        listOf(
            NetworkSecurityFixtures.LIMITS_CHECKS,
            NetworkSecurityFixtures.LIMITS_WPA,
            NetworkSecurityFixtures.LIMITS_NO_DEVICES,
            NetworkSecurityFixtures.LIMITS_NO_FINDINGS,
        ).forEach { assertText(it) }
        composeRule.onNodeWithText("What NetLucid checks").performClick()
        assertEquals(1, limitsToggled)

        uiState = state(NetworkSecurityFixtures.home, limitsExpanded = false)
        composeRule.onNodeWithText(NetworkSecurityFixtures.LIMITS_WPA).assertDoesNotExist()
    }

    @Test
    fun everyFindingHasItsSectionsAndAnAction() {
        val summaries = mapOf(
            "NS-01" to "This Wi-Fi network has no password and doesn't encrypt Wi-Fi traffic. Other people nearby " +
                "can see what isn't encrypted by the apps or websites themselves.",
            "NS-03" to "This Wi-Fi network asks you to sign in before it gives internet access. Sign-in pages are " +
                "run by whoever runs the network.",
            "NS-04" to "Web traffic on this network is set to go through a proxy. Workplaces and schools often use " +
                "one. If you didn't set it up, check your Wi-Fi settings, or ask whoever manages this phone.",
        )
        uiState = state(NetworkSecurityFixtures.open, expanded = summaries.keys)
        setContent()

        assertFact("Sign-in, This network asks you to sign in")
        assertFact("Internet access, Not verified by Android")
        summaries.forEach { (ruleId, summary) ->
            composeRule.onNodeWithTag(NetworkSecurityTestTags.finding(ruleId)).performScrollTo()
            composeRule.onNodeWithText(summary).performScrollTo().assertIsDisplayed()
        }
        assertEquals(3, composeRule.onAllNodesWithText("For your information").fetchSemanticsNodes().size)
        listOf("Why you're seeing this", "What NetLucid found", "What this doesn't show", "What you can do").forEach {
            assertEquals("$it once per finding", 3, composeRule.onAllNodesWithText(it).fetchSemanticsNodes().size)
        }
        assertText("Security type: Open (no password)")
        assertText("Android reports that this network asks you to sign in")
        assertText("A proxy is set for this network")
        val actions = composeRule.onAllNodesWithText("Open Wi-Fi settings").fetchSemanticsNodes()
        assertEquals("one action per finding", 3, actions.size)
        composeRule.onAllNodesWithText("Open Wi-Fi settings")[0].performScrollTo().performClick()
        assertEquals(listOf(UserAction.WIFI_SETTINGS), opened)
        // No mark or dismiss: nothing is stored (OD-059).
        composeRule.onNodeWithText("Mark as reviewed").assertDoesNotExist()
        composeRule.onNodeWithText("Dismiss").assertDoesNotExist()
    }

    @Test
    fun wepFindingCollapsedThenToggled() {
        uiState = state(NetworkSecurityFixtures.wep)
        setContent()

        assertText("WEP Wi-Fi security")
        assertText(
            "This Wi-Fi network uses WEP, an old kind of Wi-Fi security that can be broken in minutes. If it's " +
                "your network, switch it to WPA2 or WPA3 in your router's settings.",
        )
        composeRule.onNodeWithText("What you can do").assertDoesNotExist()
        composeRule.onNodeWithText("WEP Wi-Fi security").performClick()
        assertEquals(listOf("NS-02"), toggled)

        uiState = state(NetworkSecurityFixtures.wep, expanded = setOf("NS-02"))
        assertText("It doesn't show that anyone has broken it.")
        assertText("Open Wi-Fi settings")
    }

    @Test
    fun notOnWifiAndNoNetworkShowNoFactsOrFindings() {
        uiState = state(NetworkSecurityFixtures.mobileData)
        setContent()

        assertText("Not connected to Wi-Fi.")
        assertText("Network Security checks the Wi-Fi network you're connected to. Connect to Wi-Fi to see it here.")
        composeRule.onNodeWithText("Findings").assertDoesNotExist()
        composeRule.onNodeWithText("Security type", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(NetworkSecurityFixtures.LIMITS_NO_FINDINGS).performScrollTo().assertIsDisplayed()

        uiState = state(NetworkSecurityFixtures.noNetwork)
        assertText("No network connection.")
        composeRule.onNodeWithText("Not connected to Wi-Fi.").assertDoesNotExist()
    }

    @Test
    fun loadingAndErrorStates() {
        uiState = NetworkSecurityUiState(content = NetworkSecurityContent.Loading)
        setContent()
        assertText("Checking the Wi-Fi network…")

        uiState = NetworkSecurityUiState(content = NetworkSecurityContent.Error)
        assertText("Couldn't read this connection.")
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }
}
