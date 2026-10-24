package com.teckflame.netmeter.feature.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.95 step 7 (TC-V095-009; W-002, W-V04-001, W-V07-001, W-V09-001): Settings, About & Privacy (every privacy
 * statement, the licenses), Data management, and both of its confirmations (a shorter history period, Delete all).
 * The dialogs are only shown, never confirmed. [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun screenshots() {
        val stored = DataManagementUiState(retention = RetentionPeriod.DAYS_90)
        screenshots.capture(
            "settings",
            listOf(
                Shot("settings") {
                    SettingsScreen(
                        versionName = "0.96.0",
                        versionCode = 9600,
                        onNavigateUp = {},
                        onOpenAboutPrivacy = {},
                    )
                },
                Shot("about") {
                    AboutPrivacyScreen(
                        versionName = "0.95.0",
                        versionCode = 9500,
                        licenses = OpenSourceLicenses,
                        onNavigateUp = {},
                    )
                },
                Shot("datamanagement") { DataManagementScreen(uiState = stored, actions = DataManagementActions()) },
                Shot("datamanagement-period-dialog", scroll = false) {
                    DataManagementScreen(
                        uiState = stored.copy(pendingRetention = RetentionPeriod.DAYS_30),
                        actions = DataManagementActions(),
                    )
                },
                Shot("datamanagement-deleteall-dialog", scroll = false) {
                    DataManagementScreen(
                        uiState = stored.copy(confirmingDeleteAll = true),
                        actions = DataManagementActions(),
                    )
                },
            ),
        )
    }
}
