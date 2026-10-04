package com.teckflame.netmeter.feature.dashboard

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.feature.dashboard.component.productAreaCardTag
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
            NetMeterTheme(dynamicColor = false) {
                DashboardScreen(uiState = uiState, onOpenSettings = {}, onRetry = onRetry)
            }
        }
    }

    private fun scrollTo(id: ProductAreaId) {
        composeRule.onNodeWithTag(DASHBOARD_LIST_TAG).performScrollToNode(hasTestTag(productAreaCardTag(id)))
    }

    /** TC-V01-005: six cards with name, description, and "Planned for V0.x" chip. */
    @Test
    fun rendersSixPlannedCardsWithChips() {
        setContent(DashboardUiState.Content(productAreas))

        expectedCards.forEach { (id, name, chip) ->
            scrollTo(id)
            composeRule.onNode(hasTestTag(productAreaCardTag(id)) and hasText(name) and hasText(chip))
                .assertIsDisplayed()
        }
    }

    /** TC-V01-005 (accessibility): each card is read as one item with its planned version. */
    @Test
    fun cardIsReadAsOneItemByTalkBack() {
        setContent(DashboardUiState.Content(productAreas))

        composeRule.onNodeWithContentDescription(
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Planned for version 0.2.",
        ).assertIsDisplayed()
    }

    /** TC-V01-006: no monitoring values, scores, counts, or reassurance wording. */
    @Test
    fun showsNoMonitoringValues() {
        setContent(DashboardUiState.Content(productAreas))

        val texts = mutableListOf<String>()
        expectedCards.forEach { (id, _, _) ->
            scrollTo(id)
            composeRule.onNodeWithTag(productAreaCardTag(id)).fetchSemanticsNode().config.let { config ->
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

    /** TC-V01-007: privacy banner with approved copy. */
    @Test
    fun showsPrivacyBanner() {
        setContent(DashboardUiState.Content(productAreas))

        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
        composeRule.onNodeWithText("This version of NetMeter has no network access and collects nothing.")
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
}
