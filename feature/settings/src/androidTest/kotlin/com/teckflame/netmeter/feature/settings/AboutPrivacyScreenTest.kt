package com.teckflame.netmeter.feature.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutPrivacyScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setAboutContent() {
        composeRule.setContent {
            NetMeterTheme {
                AboutPrivacyScreen(
                    versionName = "0.1.0",
                    versionCode = 100,
                    licenses = OpenSourceLicenses,
                    onNavigateUp = {},
                )
            }
        }
    }

    /**
     * TC-V096-010 (V0.96 UX-18, L-24): the statements in short sections, each heading announced as a heading, in this
     * order; and the app's header (UX-19).
     */
    @Test
    fun theStatementsAreInSectionsWithHeadings() {
        setAboutContent()

        composeRule.onNode(hasText("NetLucid") and isHeading()).assertIsDisplayed()
        listOf("On this phone only", "What NetLucid reads", "What's stored", "Delete your data", "Open-source licenses")
            .forEach { heading ->
                composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG).performScrollToNode(hasText(heading) and isHeading())
                composeRule.onNode(hasText(heading) and isHeading()).assertIsDisplayed()
            }
    }

    /** TC-V096-010 (OD-110 A): no "Privacy policy" row while the address is the placeholder. */
    @Test
    fun thePolicyRowIsHiddenWhileTheAddressIsThePlaceholder() {
        setAboutContent()

        composeRule.onAllNodesWithTag(PRIVACY_POLICY_ROW_TAG).assertCountEquals(0)
        composeRule.onAllNodesWithText("Privacy policy").assertCountEquals(0)
    }

    /** TC-V096-010 (OD-110 A): with a published address, the row shows and opens it (in the browser, by the route). */
    @Test
    fun thePolicyRowOpensAPublishedAddress() {
        val opened = mutableListOf<String>()
        composeRule.setContent {
            NetMeterTheme {
                AboutPrivacyScreen(
                    versionName = "0.1.0",
                    versionCode = 100,
                    licenses = OpenSourceLicenses,
                    onNavigateUp = {},
                    privacyPolicyUrl = PUBLISHED,
                    onOpenPrivacyPolicy = { opened += it },
                )
            }
        }

        composeRule.onNodeWithTag(ABOUT_PRIVACY_LIST_TAG).performScrollToNode(hasTestTag(PRIVACY_POLICY_ROW_TAG))
        composeRule.onNodeWithText("Privacy policy").performClick()
        assertEquals(listOf(PUBLISHED), opened)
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
            "NetLucid is designed to work on your device. Information it reads about your network and apps " +
                "is processed on this device and is not sent to us or anyone else.",
            "This version: NetLucid reads network details and data usage only while you view them. " +
                "With Usage Access, it also reads how much data each app used, as recorded by Android, and keeps " +
                "a daily total per app on this phone for as long as you choose (90 days by default). " +
                "It does not read which apps you open or when, and has no internet access.",
            // TC-V05-022 (V0.5 step 12): App Security and Privacy Monitor, what is stored, and Delete all.
            "App Security and Privacy Monitor read which apps are installed and what access they have, such as " +
                "which permissions are allowed and which accessibility services are turned on. They read this on " +
                "this phone only, while you view them. They can't check apps in Secure Folder or a work profile, " +
                "some apps that have no icon in your app list, or Android's own core components. No findings " +
                "doesn't mean nothing is wrong.",
            // TC-V06-011 (V0.6 step 8): Network Security.
            "Network Security reads the security type of the Wi-Fi network you're connected to, whether Android " +
                "verified its internet access, whether it asks you to sign in, whether Private DNS is in use, and " +
                "whether a proxy is set. It reads this on this phone only, while you view it, and stores nothing. " +
                "It doesn't read the network's name, any address, or the proxy's host, and doesn't look for other " +
                "devices on the network. NetLucid still has no internet access.",
            "With Usage Access, App Security, Privacy Monitor, and Security Alerts compare what each app is " +
                "allowed to do, such as accessibility, the microphone, or the camera, with how much data it sent in " +
                "the background on each of the last 7 days. The comparison uses the usage history NetLucid already " +
                "keeps on this phone, runs on this phone while you view these screens, and stores nothing new.",
            // V0.9 step 9 (TC-V09-011): the baseline, the digest's stored times, and what Delete all removes.
            // V0.96 UX-18 (L-26): a new opening; the rest unchanged.
            "Each app is also compared with its own usual amount: with Usage Access, App Security, Privacy " +
                "Monitor, and Security Alerts compare how much data each app sent in the background with what it " +
                "usually sent over the last 4 weeks. NetLucid works this " +
                "out on this phone while you view these screens, from the usage history it already keeps, and " +
                "doesn't store the result. For each app it compares, it stores the day it started learning and " +
                "why, with the app's package name and a fingerprint of the app's signing certificate. This is " +
                "removed after the app is uninstalled, or when you delete all data.",
            "Security Alerts shows the findings of App Security and Network Security in one list. It is built from " +
                "the checks NetLucid runs while you view it: NetLucid keeps no list of alerts and sends no " +
                "notifications. It stores the marks you set, when you last viewed it, and when each app finding " +
                "was first shown, so it can show what's new.",
            "Stored on this phone: your daily usage history, your settings, the findings you marked as reviewed " +
                "or dismissed, when each app finding was first shown, and the day NetLucid started learning each " +
                "app's usual background data. A mark is saved with a code made from the app's package name, a " +
                "fingerprint of the app's signing certificate, the classification you marked, and the kinds of " +
                "evidence the finding had (not the evidence itself), so the finding shows again if the app " +
                "changes. A first-shown time is saved with the same code. Together they identify the app.",
            "A mark stays on this phone until you undo it, reset reviewed findings, or delete all data, or until " +
                "the marked app is uninstalled or signed with a different certificate.",
            "Delete all data, in Settings › Data management, removes your usage history, your marks, when findings " +
                "were first shown, what NetLucid learned about your apps, and when you last opened Security Alerts, " +
                "and resets your settings. It keeps only the date you used it, so the deleted days aren't copied " +
                "back from Android.",
            "Android backup and device-to-device transfer are turned off for NetLucid, so its data is not copied to " +
                "your cloud backup or to a new phone.",
        ).forEach { statement ->
            scrollToText(statement)
            composeRule.onNodeWithText(statement).assertIsDisplayed()
        }

        EXPECTED_LICENSE_NAMES.forEach { name ->
            scrollToText(name)
            composeRule.onNodeWithText(name).assertIsDisplayed()
        }
    }

    /**
     * TC-V01-016 / FR-APP-003: the in-app list names exactly the components bundled in the release APK,
     * in display order, each under its license: the Apache License 2.0, except Protocol Buffers (BSD 3-Clause,
     * repackaged inside DataStore, from V0.4). A dependency change that adds, removes, or renames a component must
     * update both the list and this test (and the dependency register).
     */
    @Test
    fun licenseListCoversEveryBundledComponent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        assertEquals(EXPECTED_LICENSE_NAMES, OpenSourceLicenses.map { context.getString(it.name) })
        OpenSourceLicenses.forEach { license ->
            val name = context.getString(license.name)
            assertEquals(
                "License of $name",
                if (name == "Protocol Buffers") "BSD 3-Clause License" else "Apache License 2.0",
                context.getString(license.licenseName),
            )
        }
        val bsd = context.getString(R.string.feature_settings_license_text_bsd_3_clause)
        assertTrue(bsd.startsWith("Copyright 2008 Google Inc. All rights reserved."))
        assertTrue(bsd.contains("Redistributions in binary form must reproduce the above copyright notice"))
    }

    private companion object {
        const val PUBLISHED = "https://netlucid.teckflame.com/privacy"

        /**
         * One entry per bundled component group on the release runtime classpath (dependency register,
         * "In-app license list check"), plus the Material Symbols icons copied into :core:designsystem.
         */
        val EXPECTED_LICENSE_NAMES = listOf(
            "AndroidX libraries",
            "Dagger and Hilt",
            "Kotlin standard library",
            "kotlinx.coroutines",
            "kotlinx.serialization",
            "javax.inject",
            "Guava ListenableFuture",
            "Okio",
            "Protocol Buffers",
            "Annotation libraries",
            "Material Symbols",
        )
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
            NetMeterTheme {
                SettingsScreen(
                    versionName = "0.96.0",
                    versionCode = 9600,
                    onNavigateUp = {},
                    onOpenAboutPrivacy = { opened++ },
                )
            }
        }

        composeRule.onNodeWithText("Theme follows your system setting.").assertIsDisplayed()
        composeRule.onNodeWithText("About & Privacy").performClick()

        assertEquals(1, opened)
    }
}
