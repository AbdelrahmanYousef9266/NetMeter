package com.teckflame.netmeter.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.teckflame.netmeter.feature.alerts.navigation.alertsScreens
import com.teckflame.netmeter.feature.alerts.navigation.navigateToSecurityAlerts
import com.teckflame.netmeter.feature.appsecurity.navigation.appSecurityScreens
import com.teckflame.netmeter.feature.appsecurity.navigation.navigateToAppDetail
import com.teckflame.netmeter.feature.appsecurity.navigation.navigateToAppSecurity
import com.teckflame.netmeter.feature.dashboard.navigation.DashboardDestination
import com.teckflame.netmeter.feature.dashboard.navigation.dashboardScreen
import com.teckflame.netmeter.feature.network.navigation.NetworkDestination
import com.teckflame.netmeter.feature.network.navigation.navigateToNetwork
import com.teckflame.netmeter.feature.network.navigation.networkScreen
import com.teckflame.netmeter.feature.networksecurity.navigation.NetworkSecurityDestination
import com.teckflame.netmeter.feature.networksecurity.navigation.navigateToNetworkSecurity
import com.teckflame.netmeter.feature.networksecurity.navigation.networkSecurityScreen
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
 * Dashboard → Settings → About & Privacy (and, V0.96 UX-07, Dashboard → About & Privacy from the privacy row),
 * Dashboard → App Security → app detail → finding (V0.5), and
 * Dashboard → Privacy Monitor → capability list → App Security's app detail (V0.5), and Dashboard → Network
 * Security, with links between Network and Network Security both ways (V0.6), and Dashboard → Security Alerts → an
 * alert (V0.7). System and predictive back return
 * to the previous screen.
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
            onOpenNetworkSecurity = navController::navigateToNetworkSecurity,
            onOpenSecurityAlerts = navController::navigateToSecurityAlerts,
            onOpenAboutPrivacy = navController::navigateToAboutPrivacy,
        )
        networkScreen(
            onNavigateUp = navController::navigateUp,
            onOpenNetworkSecurity = {
                navController.backTo<NetworkSecurityDestination>(navController::navigateToNetworkSecurity)
            },
        )
        networkSecurityScreen(
            onNavigateUp = navController::navigateUp,
            onOpenNetwork = { navController.backTo<NetworkDestination>(navController::navigateToNetwork) },
        )
        trafficScreens(navController)
        appSecurityScreens(navController)
        alertsScreens(navController)
        privacyScreens(navController, onOpenApp = navController::navigateToAppDetail)
        settingsScreen(
            versionName = versionName,
            versionCode = versionCode,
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

/**
 * The links between Network and Network Security: back to the screen when it is the one just behind (so going
 * back and forth never stacks copies of the two screens), otherwise [navigate] to it.
 */
private inline fun <reified T : Any> NavController.backTo(navigate: () -> Unit) {
    if (previousBackStackEntry?.destination?.hasRoute<T>() == true) popBackStack() else navigate()
}
