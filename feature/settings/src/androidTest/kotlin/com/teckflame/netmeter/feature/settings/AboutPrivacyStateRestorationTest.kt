package com.teckflame.netmeter.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V01-030 (NFR-COMPAT-005): an expanded license text stays expanded after saved-state restoration
 * (rememberSaveable inside the lazy list), as after a configuration change or process recreation.
 */
@RunWith(AndroidJUnit4::class)
class AboutPrivacyStateRestorationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expandedLicenseSurvivesStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            NetMeterTheme(dynamicColor = false) {
                AboutPrivacyScreen(
                    versionName = "0.1.0",
                    versionCode = 100,
                    licenses = OpenSourceLicenses,
                    onNavigateUp = {},
                )
            }
        }

        // The first license entry is "AndroidX libraries"; scroll to it and expand its text.
        val list = composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG)
        list.performScrollToNode(hasText("AndroidX libraries"))
        composeRule.onAllNodesWithContentDescription("Show license text").onFirst().performClick()
        // The expanded text opens below the heading, which can sit at the bottom of the screen (the V0.5 privacy
        // statements made the page longer; API 36 CI, 2026-10-10): scroll to it before asserting.
        list.performScrollToNode(hasText(LICENSE_TEXT_START, substring = true))
        composeRule.onNodeWithText(LICENSE_TEXT_START, substring = true).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        list.performScrollToNode(hasText(LICENSE_TEXT_START, substring = true))
        composeRule.onNodeWithText(LICENSE_TEXT_START, substring = true).assertIsDisplayed()
        list.performScrollToNode(hasContentDescription("Hide license text"))
        composeRule.onAllNodesWithContentDescription("Hide license text").onFirst().assertIsDisplayed()
    }

    private companion object {
        /** Opening words of the bundled Apache-2.0 text (feature_settings_license_text_apache_2_0). */
        const val LICENSE_TEXT_START = "Apache License Version 2.0, January 2004"
    }
}
