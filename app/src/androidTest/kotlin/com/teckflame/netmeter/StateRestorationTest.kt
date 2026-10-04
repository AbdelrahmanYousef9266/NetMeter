package com.teckflame.netmeter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * TC-V01-030 (NFR-COMPAT-005): UI state survives activity recreation, as on rotation or another
 * configuration change. Process death ("Don't keep activities") is checked manually; see the V0.1 Test Plan.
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
        composeRule.onNodeWithText("Version 0.1.0 (100)").assertIsDisplayed()

        recreateActivity()

        // Still on About & Privacy, and the back stack (Dashboard → Settings → About) is intact.
        composeRule.onNodeWithText("Version 0.1.0 (100)").assertIsDisplayed()
        pressSystemBack()
        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()
        pressSystemBack()
        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
    }

    @Test
    fun dashboardContentSurvivesRecreation() {
        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()

        recreateActivity()

        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
    }
}
