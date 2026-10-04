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

/** TC-V01-008: Dashboard → Settings → About & Privacy, and system back returns step by step. */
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
        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()

        composeRule.onNodeWithText("About & Privacy").performClick()
        composeRule.onNodeWithText("Version 0.1.0 (100)").assertIsDisplayed()

        pressSystemBack()
        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()

        pressSystemBack()
        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
    }

    @Test
    fun upButtonReturnsToPreviousScreen() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()

        composeRule.onNodeWithText("All data stays on this device").assertIsDisplayed()
    }
}
