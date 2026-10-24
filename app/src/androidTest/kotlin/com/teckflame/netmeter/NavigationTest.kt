package com.teckflame.netmeter

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.feature.alerts.AlertsTestTags
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import com.teckflame.netmeter.feature.network.NetworkTestTags
import com.teckflame.netmeter.feature.networksecurity.NetworkSecurityTestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * TC-V01-008, TC-V02-009, TC-V03-010: Dashboard → Settings → About & Privacy, Dashboard → Network,
 * Dashboard → Traffic, and back step by step. TC-V06-007: Dashboard → Network Security, and the Network screen's
 * link to Network Security. TC-V07-013: Dashboard → Security Alerts, back with Back and with Up.
 */
@HiltAndroidTest
class NavigationTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun pressSystemBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun navigatesForwardAndBack() {
        composeRule.assertDashboardBannerDisplayed()

        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.waitUntilDisplayed(hasText("Theme follows your system setting."))

        composeRule.onNodeWithText("About & Privacy").performClick()
        // About's header (V0.96 UX-19); Settings has the same header, so this waits until About is the only screen.
        composeRule.waitUntilDisplayed(hasText("Version 0.96.0 (9600)"))

        pressSystemBack()
        composeRule.waitUntilDisplayed(hasText("Theme follows your system setting."))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    /** TC-V02-009: the available Network card opens the Network screen; back returns to the dashboard. */
    @Test
    fun networkCardOpensNetworkScreenAndBackReturns() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val networkCardTag = DashboardTestTags.productAreaCard(ProductAreaId.NETWORK)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(networkCardTag))
        composeRule.onNodeWithTag(networkCardTag).performClick()

        // Only the Network screen has an Up button here; the dashboard is the root.
        composeRule.waitUntilDisplayed(hasContentDescription("Navigate up"))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    /**
     * TC-V03-010: the available Traffic card opens the Traffic screen; back returns to the dashboard. The per-app
     * section depends on the device's Usage Access setting, so only the always-present "Now" section is checked.
     */
    @Test
    fun trafficCardOpensTrafficScreenAndBackReturns() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val trafficCardTag = DashboardTestTags.productAreaCard(ProductAreaId.TRAFFIC)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(trafficCardTag))
        composeRule.onNodeWithTag(trafficCardTag).performClick()

        composeRule.waitUntilDisplayed(hasText("Now"))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    private fun openCard(id: ProductAreaId) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val tag = DashboardTestTags.productAreaCard(id)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performClick()
    }

    /** V0.5 step 11 (UI-SCR-001 V0.5): the App Security card opens App Security; back returns to the dashboard. */
    @Test
    fun appSecurityCardOpensAppSecurityAndBackReturns() {
        openCard(ProductAreaId.APP_SECURITY)

        composeRule.waitUntilDisplayed(hasText("App Security") and isHeading())
        // The card's title row: since V0.96 UX-06 its lines are collapsed after the screen's first view.
        composeRule.waitUntilDisplayed(hasText("What NetLucid checks"))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    /** V0.5 step 11: the Privacy Monitor card opens UI-SCR-040; back returns to the dashboard. */
    @Test
    fun privacyCardOpensPrivacyMonitorAndBackReturns() {
        openCard(ProductAreaId.PRIVACY_MONITOR)

        composeRule.waitUntilDisplayed(
            hasText("These apps are allowed to use these features. Being allowed doesn't mean an app is using them."),
        )

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    /** TC-V06-007 (V0.6 step 7): the Network Security card opens UI-SCR-050; back returns to the dashboard. */
    @Test
    fun networkSecurityCardOpensNetworkSecurityAndBackReturns() {
        openCard(ProductAreaId.NETWORK_SECURITY)

        composeRule.waitUntilDisplayed(hasText("Network Security") and isHeading())
        // The card's title row: since V0.96 UX-06 its lines are collapsed after the screen's first view, so a line
        // of the card is no longer asserted here (NetworkSecurityScreenTest checks the lines).
        composeRule.waitUntilDisplayed(hasText("What NetLucid checks"))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    /**
     * TC-V06-007: on Wi-Fi, the Network screen's Wi-Fi section opens Network Security, and Up returns to the Network
     * screen. Skipped without a Wi-Fi connection (the Wi-Fi section, and so the link, exists only on Wi-Fi).
     */
    @Test
    fun networkScreenLinksToNetworkSecurity() {
        openCard(ProductAreaId.NETWORK)
        val link = runCatching {
            composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
                composeRule.onAllNodesWithTag(NetworkTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(NetworkTestTags.LIST).performScrollToNode(hasText("Open Network Security"))
        }
        assumeTrue("Needs a Wi-Fi connection", link.isSuccess)

        composeRule.onNodeWithText("Open Network Security").performClick()
        // V0.9 step 8 CI (API 33): wait for the screen's content, then bring the card into view before asserting.
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText("What NetLucid checks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(NetworkSecurityTestTags.LIST).performScrollToNode(hasText("What NetLucid checks"))
        composeRule.waitUntilDisplayed(hasText("What NetLucid checks"))

        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        composeRule.waitUntilDisplayed(hasTestTag(NetworkTestTags.LIST))
    }

    /**
     * TC-V07-013 (V0.7 step 11, UI-SCR-060): the Security Alerts card opens the alert center; Back returns to the
     * dashboard, and so does Up. App Security and Network Security keep their own screens (tests above).
     */
    @Test
    fun securityAlertsCardOpensTheAlertCenterAndBackAndUpReturn() {
        openCard(ProductAreaId.SECURITY_ALERTS)
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag(AlertsTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntilDisplayed(hasText("Security Alerts") and isHeading())
        composeRule.waitUntilDisplayed(hasText("What NetLucid checks"))

        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()

        openCard(ProductAreaId.SECURITY_ALERTS)
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag(AlertsTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        composeRule.assertDashboardBannerDisplayed()
    }

    @Test
    fun upButtonReturnsToPreviousScreen() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()

        composeRule.assertDashboardBannerDisplayed()
    }

    private companion object {
        const val LOAD_TIMEOUT_MILLIS = 5_000L
    }
}
