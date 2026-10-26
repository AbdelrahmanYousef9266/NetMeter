package com.teckflame.netmeter.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Expected copy from UI-SCR-001: name, description, chip text. */
    private val expectedCards = listOf(
        Triple(ProductAreaId.NETWORK, "Network", "Planned for V0.2"),
        Triple(ProductAreaId.TRAFFIC, "Traffic", "Planned for V0.3"),
        Triple(ProductAreaId.APP_SECURITY, "App Security", "Planned for V0.5"),
        Triple(ProductAreaId.NETWORK_SECURITY, "Network Security", "Planned for V0.6"),
        Triple(ProductAreaId.PRIVACY_MONITOR, "Privacy Monitor", "Planned for V0.5"),
        Triple(ProductAreaId.SECURITY_ALERTS, "Security Alerts", "Planned for V0.7"),
    )

    private val productAreas = listOf(
        ProductArea(ProductAreaId.NETWORK, Availability.Planned(ReleaseVersion(0, 2))),
        ProductArea(ProductAreaId.TRAFFIC, Availability.Planned(ReleaseVersion(0, 3))),
        ProductArea(ProductAreaId.APP_SECURITY, Availability.Planned(ReleaseVersion(0, 5))),
        ProductArea(ProductAreaId.NETWORK_SECURITY, Availability.Planned(ReleaseVersion(0, 6))),
        ProductArea(ProductAreaId.PRIVACY_MONITOR, Availability.Planned(ReleaseVersion(0, 5))),
        ProductArea(ProductAreaId.SECURITY_ALERTS, Availability.Planned(ReleaseVersion(0, 7))),
    )

    private fun setContent(uiState: DashboardUiState, onRetry: () -> Unit = {}) {
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(uiState = uiState, onOpenSettings = {}, onRetry = onRetry)
            }
        }
    }

    /**
     * Scrolls the dashboard list to a card. Needed for correctness: the cards are list items, and the
     * lower ones are below the visible area on any phone screen.
     */
    private fun scrollTo(id: ProductAreaId) {
        composeRule.onNodeWithTag(DashboardTestTags.LIST)
            .performScrollToNode(hasTestTag(DashboardTestTags.productAreaCard(id)))
    }

    /** TC-V01-005: six cards with name, description, and "Planned for V0.x" chip. */
    @Test
    fun rendersSixPlannedCardsWithChips() {
        setContent(DashboardUiState.Content(productAreas))

        expectedCards.forEach { (id, name, chip) ->
            scrollTo(id)
            composeRule.onNode(hasTestTag(DashboardTestTags.productAreaCard(id)) and hasText(name) and hasText(chip))
                .assertIsDisplayed()
        }
    }

    /**
     * TC-V01-005 (accessibility): each card is read by TalkBack as one item whose description matches
     * the UI/UX specification exactly (UI-SCR-001), using the real Android resources on the device.
     * The same copy is also checked on the JVM by ProductAreaAccessibilityDescriptionTest.
     */
    @Test
    fun cardIsReadAsOneItemByTalkBack() {
        setContent(DashboardUiState.Content(productAreas))

        expectedDescriptions.forEach { (id, description) ->
            scrollTo(id)
            composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(id))
                .assertContentDescriptionEquals(description)
                .assertIsDisplayed()
        }
    }

    /** Expected TalkBack text per card, from the UI/UX specification and roadmap versions. */
    private val expectedDescriptions = listOf(
        ProductAreaId.NETWORK to
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Planned for version 0.2.",
        ProductAreaId.TRAFFIC to "Traffic. Live data rates and per-app data usage. Planned for version 0.3.",
        ProductAreaId.APP_SECURITY to
            "App Security. Review apps' permissions and special access. Planned for version 0.5.",
        ProductAreaId.NETWORK_SECURITY to
            "Network Security. Check your Wi-Fi network's security, sign-in pages, and Private DNS. " +
            "Planned for version 0.6.",
        ProductAreaId.PRIVACY_MONITOR to
            "Privacy Monitor. See which apps can use your microphone, camera, and other sensitive capabilities. " +
            "Planned for version 0.5.",
        ProductAreaId.SECURITY_ALERTS to
            "Security Alerts. Explained findings from NetLucid's on-device checks. Planned for version 0.7.",
    )

    /** TC-V01-006: no monitoring values, scores, counts, or reassurance wording. */
    @Test
    fun showsNoMonitoringValues() {
        setContent(DashboardUiState.Content(productAreas))

        val texts = mutableListOf<String>()
        expectedCards.forEach { (id, _, _) ->
            scrollTo(id)
            composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(id)).fetchSemanticsNode().config.let { config ->
                config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
                config.getOrNull(SemanticsProperties.ContentDescription)?.let { texts += it }
            }
        }
        assertEquals("all six cards inspected", true, texts.isNotEmpty())

        val forbidden = listOf("safe", "protected", "secure ", "score", "threat", "risk", "%")
        texts.forEach { text ->
            forbidden.forEach { word ->
                assertFalse("\"$text\" contains \"$word\"", text.lowercase().contains(word))
            }
            // The only numbers allowed are roadmap versions such as "0.2".
            val withoutVersions = text.replace(Regex("""\d+\.\d+"""), "")
            assertFalse("\"$text\" contains a number other than a version", withoutVersions.any { it.isDigit() })
        }
    }

    /** TC-V01-007, TC-V02-010, TC-V03-017, TC-V04-014, TC-V05-022: privacy banner with the V0.5 copy (step 12). */
    @Test
    fun showsPrivacyBanner() {
        setContent(DashboardUiState.Content(productAreas))

        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
        composeRule.onNodeWithText(
            "NetLucid reads your network details, data usage, and the access your apps have, to show them to " +
                "you. It keeps a daily usage history on this phone only and has no internet access.",
        )
            .assertIsDisplayed()
    }

    /** FR-DASH-003: loading state. */
    @Test
    fun showsLoadingIndicator() {
        setContent(DashboardUiState.Loading)

        composeRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    /** FR-DASH-003: error state offers a retry. */
    @Test
    fun errorStateRetries() {
        var retries = 0
        setContent(DashboardUiState.Error, onRetry = { retries++ })

        composeRule.onNodeWithText("Couldn't load the dashboard.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()

        assertTrue(retries == 1)
    }

    /** TC-V02-008: the available Network card shows its summary, is read as one item, and opens the screen. */
    @Test
    fun availableNetworkCardShowsSummaryAndOpens() {
        val opened = mutableListOf<ProductAreaId>()
        val areas = listOf(ProductArea(ProductAreaId.NETWORK, Availability.Available)) + productAreas.drop(1)
        val summary = NetworkCardSummary(
            listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_internet_verified),
        )
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(areas, summary),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }
        scrollTo(ProductAreaId.NETWORK)

        composeRule.onNodeWithText("Wi-Fi · Internet access verified", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.NETWORK))
            .assertContentDescriptionEquals(
                "Network. Connection type, IP and DNS details, and Wi-Fi signal. Wi-Fi. Internet access verified.",
            )
            .performClick()
        // Planned cards stay unclickable.
        scrollTo(ProductAreaId.TRAFFIC)
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.TRAFFIC)).performClick()

        assertEquals(listOf(ProductAreaId.NETWORK), opened)
    }

    /** TC-V03-008 (FR-DASH-006, UI-SCR-001 V0.3): the Traffic card shows the live rate, is read in words, opens. */
    @Test
    fun availableTrafficCardShowsTheLiveRateAndOpens() {
        val opened = mutableListOf<ProductAreaId>()
        val areas = productAreas.map {
            if (it.id == ProductAreaId.TRAFFIC) ProductArea(ProductAreaId.TRAFFIC, Availability.Available) else it
        }
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        areas,
                        trafficSummary = TrafficCardSummary.Live(1_200_000.0, 80_000.0),
                    ),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }
        scrollTo(ProductAreaId.TRAFFIC)

        composeRule.onNodeWithText("↓ 1.2\u00A0MB/s · ↑ 80\u00A0kB/s", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.TRAFFIC))
            .assertContentDescriptionEquals(
                "Traffic. Live data rates and per-app data usage. " +
                    "Download 1.2 megabytes per second, upload 80 kilobytes per second.",
            )
            .performClick()

        assertEquals(listOf(ProductAreaId.TRAFFIC), opened)
    }

    /** TC-V03-008: before the second reading the Traffic card says "Measuring…". */
    @Test
    fun trafficCardMeasuringBeforeTheSecondReading() {
        val areas = productAreas.map {
            if (it.id == ProductAreaId.TRAFFIC) ProductArea(ProductAreaId.TRAFFIC, Availability.Available) else it
        }
        setContent(DashboardUiState.Content(areas, trafficSummary = TrafficCardSummary.Measuring))
        scrollTo(ProductAreaId.TRAFFIC)

        composeRule.onNodeWithText("Measuring…", useUnmergedTree = true).assertIsDisplayed()
    }

    /**
     * TC-V05-013 (UI-SCR-001 V0.5): the App Security card shows counts from the last scan (matching App Security's
     * list sections) and opens App Security; the Privacy Monitor card has its fixed line and opens Privacy Monitor.
     * Counts only, no warning words.
     */
    @Test
    fun appSecurityAndPrivacyCardsAreAvailableWithTheirSummaries() {
        val opened = mutableListOf<ProductAreaId>()
        val areas = productAreas.map {
            if (it.id == ProductAreaId.APP_SECURITY || it.id == ProductAreaId.PRIVACY_MONITOR) {
                ProductArea(it.id, Availability.Available)
            } else {
                it
            }
        }
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(
                        areas,
                        appSecuritySummary = AppSecurityCardSummary.Counts(1, 2, 0),
                    ),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }

        scrollTo(ProductAreaId.APP_SECURITY)
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.APP_SECURITY))
            .assertContentDescriptionEquals(
                "App Security. Review apps' permissions and special access. Review recommended (1). " +
                    "For your information (2).",
            )
            .performClick()
        scrollTo(ProductAreaId.PRIVACY_MONITOR)
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.PRIVACY_MONITOR))
            .assertContentDescriptionEquals(
                // V0.96 UX-02 (L-28): the repeated line is gone.
                "Privacy Monitor. See which apps can use your microphone, camera, and other sensitive " +
                    "capabilities.",
            )
            .performClick()

        assertEquals(listOf(ProductAreaId.APP_SECURITY, ProductAreaId.PRIVACY_MONITOR), opened)
    }

    /**
     * TC-V06-007 (UI-SCR-001 V0.6): the Network Security card is available, says what it checks before the screen
     * was first opened, then shows the last check's finding count, and opens Network Security. No warning words.
     */
    @Test
    fun networkSecurityCardIsAvailableWithTheLastCheck() {
        val opened = mutableListOf<ProductAreaId>()
        val areas = productAreas.map {
            if (it.id == ProductAreaId.NETWORK_SECURITY) ProductArea(it.id, Availability.Available) else it
        }
        var summary by mutableStateOf<NetworkSecurityCardSummary>(NetworkSecurityCardSummary.NotChecked)
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(areas, networkSecuritySummary = summary),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }
        val card = composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.NETWORK_SECURITY))
        val description = "Network Security. Check your Wi-Fi network's security, sign-in pages, and Private DNS."

        scrollTo(ProductAreaId.NETWORK_SECURITY)
        card.assertContentDescriptionEquals("$description Check the Wi-Fi network you're connected to.")
        composeRule.onNodeWithText("Planned for V0.6", useUnmergedTree = true).assertDoesNotExist()

        summary = NetworkSecurityCardSummary.LastCheck(onWifi = true, findings = 2)
        card.assertContentDescriptionEquals("$description Last check: Wi-Fi. For your information (2).")
        summary = NetworkSecurityCardSummary.LastCheck(onWifi = true, findings = 0)
        // V0.95 step 8 (RISK-054 option B): says which checks.
        card.assertContentDescriptionEquals(
            "$description Last check: Wi-Fi. No findings from NetLucid's network checks.",
        )
        summary = NetworkSecurityCardSummary.LastCheck(onWifi = false, findings = 0)
        card.assertContentDescriptionEquals("$description Last check: not on Wi-Fi.")

        card.performClick()
        assertEquals(listOf(ProductAreaId.NETWORK_SECURITY), opened)
    }

    /**
     * TC-V096-006 (V0.96 UX-07): the top line shows "New since your last visit ({n})", else "Review recommended
     * ({n})", only when a count is above 0 (never an "all clear", RISK-054), and opens Security Alerts.
     */
    @Test
    fun theTopLineShowsOnlyACountAboveZeroAndOpensSecurityAlerts() {
        val opened = mutableListOf<ProductAreaId>()
        var summary by mutableStateOf<SecurityAlertsCardSummary>(SecurityAlertsCardSummary.NotChecked)
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(productAreas, securityAlertsSummary = summary),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }
        composeRule.onAllNodesWithTag(DashboardTestTags.TOP_SUMMARY).assertCountEquals(0)

        summary = SecurityAlertsCardSummary.Counts(reviewRecommended = 0, forYourInformation = 2, marked = 1)
        composeRule.onAllNodesWithTag(DashboardTestTags.TOP_SUMMARY).assertCountEquals(0)

        summary = SecurityAlertsCardSummary.Counts(1, 2, 0, newSinceLastVisit = 2)
        composeRule.onNodeWithTag(DashboardTestTags.TOP_SUMMARY)
            .assertTextEquals("New since your last visit (2)")
            .assertHeightIsAtLeast(48.dp)
        summary = SecurityAlertsCardSummary.Counts(1, 2, 0, newSinceLastVisit = 0)
        composeRule.onNodeWithTag(
            DashboardTestTags.TOP_SUMMARY,
        ).assertTextEquals("Review recommended (1)").performClick()
        assertEquals(listOf(ProductAreaId.SECURITY_ALERTS), opened)
    }

    /**
     * TC-V096-006 (V0.96 UX-07, L-04): after the first launch the privacy card is one row, "All data stays on this
     * device", a button that TalkBack announces as "Open About & Privacy", opening About & Privacy.
     */
    @Test
    fun afterTheFirstLaunchThePrivacyCardIsARowThatOpensAboutAndPrivacy() {
        var aboutOpened = 0
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(productAreas, privacyCardFull = false),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenAboutPrivacy = { aboutOpened++ },
                )
            }
        }
        composeRule.onAllNodesWithText("NetLucid reads your network details", substring = true).assertCountEquals(0)
        val row = composeRule.onNode(hasText("All data stays on this device") and hasClickAction())
        row.assert(
            SemanticsMatcher("Open About & Privacy") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open About & Privacy"
            },
        )
        row.performClick()
        assertEquals(1, aboutOpened)
    }

    /** Before any scan, and with no R-01 finding, the App Security card never says "Review recommended". */
    @Test
    fun appSecurityCardWithoutReviewRecommended() {
        val areas = productAreas.map {
            if (it.id == ProductAreaId.APP_SECURITY) ProductArea(it.id, Availability.Available) else it
        }
        setContent(DashboardUiState.Content(areas))
        scrollTo(ProductAreaId.APP_SECURITY)
        composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.APP_SECURITY))
            .assertContentDescriptionEquals(
                "App Security. Review apps' permissions and special access. Check the access your apps have.",
            )
    }

    /**
     * TC-V07-013 (UI-SCR-001 V0.7, step 11): the Security Alerts card is available, says what it checks before any
     * check, then shows the alert center's counts only (no badge, no dot, no other number), and opens the alert
     * center.
     */
    @Test
    fun securityAlertsCardShowsCountsOnlyAndOpens() {
        val opened = mutableListOf<ProductAreaId>()
        val areas = productAreas.map {
            if (it.id == ProductAreaId.SECURITY_ALERTS) ProductArea(it.id, Availability.Available) else it
        }
        var summary by mutableStateOf<SecurityAlertsCardSummary>(SecurityAlertsCardSummary.NotChecked)
        composeRule.setContent {
            NetMeterTheme {
                DashboardScreen(
                    uiState = DashboardUiState.Content(areas, securityAlertsSummary = summary),
                    onOpenSettings = {},
                    onRetry = {},
                    onOpenProductArea = { opened += it },
                )
            }
        }
        val card = composeRule.onNodeWithTag(DashboardTestTags.productAreaCard(ProductAreaId.SECURITY_ALERTS))
        val description = "Security Alerts. Explained findings from NetLucid's on-device checks."

        scrollTo(ProductAreaId.SECURITY_ALERTS)
        card.assertContentDescriptionEquals("$description Check your apps and network.")
        composeRule.onNodeWithText("Planned for V0.7", useUnmergedTree = true).assertDoesNotExist()

        summary = SecurityAlertsCardSummary.Counts(reviewRecommended = 1, forYourInformation = 2, marked = 3)
        card.assertContentDescriptionEquals(
            "$description Review recommended (1). For your information (2). Reviewed or dismissed (3).",
        )
        // V0.96 UX-08 (OD-109 B): one count shown, as plain text; TalkBack reads all of them (above).
        composeRule.onNodeWithText("Review recommended (1)", useUnmergedTree = true).assertIsDisplayed()
        val texts = card.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        val numbers = texts.joinToString(" ").filter { it.isDigit() }
        assertEquals("only the most important count", "1", numbers)

        // V0.9 step 8 (OD-096): "New since your last visit (n)" first, only when n > 0 (owner decision).
        summary = SecurityAlertsCardSummary.Counts(1, 2, 0, newSinceLastVisit = 2)
        card.assertContentDescriptionEquals(
            "$description New since your last visit (2). Review recommended (1). For your information (2).",
        )
        summary = SecurityAlertsCardSummary.Counts(1, 2, 0, newSinceLastVisit = 0)
        card.assertContentDescriptionEquals("$description Review recommended (1). For your information (2).")

        summary = SecurityAlertsCardSummary.Counts(reviewRecommended = 0, forYourInformation = 0, marked = 0)
        card.assertContentDescriptionEquals("$description No findings from NetLucid's checks.")

        card.performClick()
        assertEquals(listOf(ProductAreaId.SECURITY_ALERTS), opened)
    }
}
