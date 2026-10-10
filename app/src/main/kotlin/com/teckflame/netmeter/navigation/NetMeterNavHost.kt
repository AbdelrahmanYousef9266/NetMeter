package com.teckflame.netmeter.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.teckflame.netmeter.feature.appsecurity.navigation.appSecurityScreens
import com.teckflame.netmeter.feature.appsecurity.navigation.navigateToAppDetail
import com.teckflame.netmeter.feature.appsecurity.navigation.navigateToAppSecurity
import com.teckflame.netmeter.feature.dashboard.navigation.DashboardDestination
import com.teckflame.netmeter.feature.dashboard.navigation.dashboardScreen
import com.teckflame.netmeter.feature.network.navigation.navigateToNetwork
import com.teckflame.netmeter.feature.network.navigation.networkScreen
import com.teckflame.netmeter.feature.privacy.navigation.navigateToPrivacy
import com.teckflame.netmeter.feature.privacy.navigation.privacyScreens
import com.teckflame.netmeter.feature.settings.navigation.aboutPrivacyScreen
import com.teckflame.netmeter.feature.settings.navigation.dataManagementScreen
import com.teckflame.netmeter.feature.settings.navigation.navigateToAboutPrivacy
import com.teckflame.netmeter.feature.settings.navigation.navigateToDataManagement
import com.teckflame.netmeter.feature.settings.navigation.navigateToSettings
import com.teckflame.netmeter.feature.settings.navigation.settingsScreen
import com.teckflame.netmeter.feature.traffic.navigation.navigateToTraffic
import com.teckflame.netmeter.feature.traffic.navigation.trafficScreens

/**
 * App navigation graph (UI/UX Specification, navigation graph):
 * Dashboard → Network (V0.2), Dashboard → Traffic → App usage / Usage Access rationale (V0.3),
 * Dashboard → Settings → About & Privacy, Dashboard → App Security → app detail → finding (V0.5), and
 * Dashboard → Privacy Monitor → capability list → App Security's app detail (V0.5). System and predictive back
 * return to the previous screen.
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
            onOpenTraffic = navController::navigateToTraffic,
            onOpenAppSecurity = navController::navigateToAppSecurity,
            onOpenPrivacy = navController::navigateToPrivacy,
        )
        networkScreen(onNavigateUp = navController::navigateUp)
        trafficScreens(navController)
        appSecurityScreens(navController)
        privacyScreens(navController, onOpenApp = navController::navigateToAppDetail)
        settingsScreen(
            onNavigateUp = navController::navigateUp,
            onOpenAboutPrivacy = navController::navigateToAboutPrivacy,
            onOpenDataManagement = navController::navigateToDataManagement,
        )
        dataManagementScreen(onNavigateUp = navController::navigateUp)
        aboutPrivacyScreen(
            versionName = versionName,
            versionCode = versionCode,
            onNavigateUp = navController::navigateUp,
        )
    }
}
