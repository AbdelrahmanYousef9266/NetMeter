package com.teckflame.netmeter.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutPrivacyScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setAboutContent() {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                AboutPrivacyScreen(
                    versionName = "0.1.0",
                    versionCode = 100,
                    licenses = OpenSourceLicenses,
                    onNavigateUp = {},
                )
            }
        }
    }

    private fun scrollToText(text: String) {
        composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG).performScrollToNode(hasText(text))
    }

    /** TC-V01-009: version, privacy statements (UI-SCR-003), and license entries. */
    @Test
    fun showsVersionPrivacyStatementsAndLicenses() {
        setAboutContent()

        composeRule.onNodeWithText("Version 0.1.0 (100)").assertIsDisplayed()

        listOf(
            "NetMeter is designed to work on your device. Information it reads about your network and apps " +
                "is processed on this device and is not sent to us or anyone else.",
            "This version: NetMeter collects nothing and has no network access.",
            "Android backup is turned off for NetMeter, so its data is not copied to your cloud backup.",
        ).forEach { statement ->
            scrollToText(statement)
            composeRule.onNodeWithText(statement).assertIsDisplayed()
        }

        listOf(
            "AndroidX libraries",
            "Dagger and Hilt",
            "Kotlin standard library",
            "kotlinx.coroutines",
            "kotlinx.serialization",
            "javax.inject",
            "Guava ListenableFuture",
            "Annotation libraries",
            "Material Symbols",
        ).forEach { name ->
            scrollToText(name)
            composeRule.onNodeWithText(name).assertIsDisplayed()
        }
    }

    @Test
    fun licenseListCoversEveryBundledComponent() {
        assertEquals(9, OpenSourceLicenses.size)
    }
}

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** UI-SCR-002: About & Privacy entry opens About & Privacy; theme note shown. */
    @Test
    fun aboutPrivacyEntryInvokesCallback() {
        var opened = 0
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                SettingsScreen(onNavigateUp = {}, onOpenAboutPrivacy = { opened++ })
            }
        }

        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()
        composeRule.onNodeWithText("About & Privacy").performClick()

        assertEquals(1, opened)
    }
}
