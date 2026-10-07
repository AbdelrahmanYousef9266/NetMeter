package com.teckflame.netmeter.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.settings.AboutPrivacyScreen
import com.teckflame.netmeter.feature.settings.DataManagementRoute
import com.teckflame.netmeter.feature.settings.SettingsScreen
import com.teckflame.netmeter.feature.settings.license.OpenSourceLicenses
import kotlinx.serialization.Serializable

/** Type-safe navigation destination of Settings (UI-SCR-002). */
@Serializable
data object SettingsDestination

/** Type-safe navigation destination of About & Privacy (UI-SCR-003). */
@Serializable
data object AboutPrivacyDestination

fun NavController.navigateToSettings() = navigate(SettingsDestination)

/** Type-safe navigation destination of Data management (UI-SCR-023). */
@Serializable
data object DataManagementDestination

fun NavController.navigateToAboutPrivacy() = navigate(AboutPrivacyDestination)

fun NavController.navigateToDataManagement() = navigate(DataManagementDestination)

fun NavGraphBuilder.settingsScreen(
    onNavigateUp: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    onOpenDataManagement: () -> Unit,
) {
    composable<SettingsDestination> {
        SettingsScreen(
            onNavigateUp = onNavigateUp,
            onOpenAboutPrivacy = onOpenAboutPrivacy,
            onOpenDataManagement = onOpenDataManagement,
        )
    }
}

fun NavGraphBuilder.dataManagementScreen(onNavigateUp: () -> Unit) {
    composable<DataManagementDestination> { DataManagementRoute(onNavigateUp = onNavigateUp) }
}

/** @param versionName and [versionCode] are supplied by `:app` from its BuildConfig. */
fun NavGraphBuilder.aboutPrivacyScreen(versionName: String, versionCode: Long, onNavigateUp: () -> Unit) {
    composable<AboutPrivacyDestination> {
        AboutPrivacyScreen(
            versionName = versionName,
            versionCode = versionCode,
            licenses = OpenSourceLicenses,
            onNavigateUp = onNavigateUp,
        )
    }
}
