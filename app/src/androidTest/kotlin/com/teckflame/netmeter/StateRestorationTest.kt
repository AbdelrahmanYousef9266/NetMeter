package com.teckflame.netmeter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.feature.alerts.AlertsTestTags
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * TC-V01-030 (NFR-COMPAT-005): UI state survives activity recreation, as on rotation or another
 * configuration change. Process death ("Don't keep activities") is checked manually; see the V0.1 Test Plan.
 * TC-V07-014: Security Alerts keeps its filter across recreation (process death: `AlertsViewModelsTest`).
 */
@HiltAndroidTest
class StateRestorationTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun recreateActivity() {
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }

    private fun pressSystemBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun navigationBackStackSurvivesRecreation() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("About & Privacy").performClick()
        composeRule.onNodeWithText("Version 0.95.0 (9500)").assertIsDisplayed()

        recreateActivity()

        // Still on About & Privacy, and the back stack (Dashboard → Settings → About) is intact.
        composeRule.onNodeWithText("Version 0.95.0 (9500)").assertIsDisplayed()
        pressSystemBack()
        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()
        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    @Test
    fun securityAlertsFilterSurvivesRecreation() {
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val card = DashboardTestTags.productAreaCard(ProductAreaId.SECURITY_ALERTS)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(card))
        composeRule.onNodeWithTag(card).performClick()
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithTag(AlertsTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Apps").performClick()
        composeRule.onNodeWithText("Apps").assertIsSelected()

        recreateActivity()

        composeRule.onNodeWithText("Apps").assertIsSelected()
        pressSystemBack()
        composeRule.assertDashboardBannerDisplayed()
    }

    @Test
    fun dashboardContentSurvivesRecreation() {
        composeRule.assertDashboardBannerDisplayed()

        recreateActivity()

        composeRule.assertDashboardBannerDisplayed()
    }

    private companion object {
        const val WAIT_MILLIS = 10_000L
    }
}
