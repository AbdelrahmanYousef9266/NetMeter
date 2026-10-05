package com.teckflame.netmeter.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.teckflame.netmeter.feature.dashboard.navigation.DashboardDestination
import com.teckflame.netmeter.feature.dashboard.navigation.dashboardScreen
import com.teckflame.netmeter.feature.network.navigation.navigateToNetwork
import com.teckflame.netmeter.feature.network.navigation.networkScreen
import com.teckflame.netmeter.feature.settings.navigation.aboutPrivacyScreen
import com.teckflame.netmeter.feature.settings.navigation.navigateToAboutPrivacy
import com.teckflame.netmeter.feature.settings.navigation.navigateToSettings
import com.teckflame.netmeter.feature.settings.navigation.settingsScreen

/**
 * App navigation graph (UI/UX Specification, navigation graph):
 * Dashboard → Network (V0.2), and Dashboard → Settings → About & Privacy. System and predictive back return to
 * the previous screen.
 * Features never navigate to each other directly; `:app` connects them here.
 */
@Composable
fun NetMeterNavHost(versionName: String, versionCode: Long, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = DashboardDestination,
        modifier = modifier,
    ) {
        dashboardScreen(
            onOpenSettings = navController::navigateToSettings,
            onOpenNetwork = navController::navigateToNetwork,
        )
        networkScreen(onNavigateUp = navController::navigateUp)
        settingsScreen(
            onNavigateUp = navController::navigateUp,
            onOpenAboutPrivacy = navController::navigateToAboutPrivacy,
        )
        aboutPrivacyScreen(
            versionName = versionName,
            versionCode = versionCode,
            onNavigateUp = navController::navigateUp,
        )
    }
}
