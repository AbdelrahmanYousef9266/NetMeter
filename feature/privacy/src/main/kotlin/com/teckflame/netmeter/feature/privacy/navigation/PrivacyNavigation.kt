package com.teckflame.netmeter.feature.privacy.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.teckflame.netmeter.feature.privacy.CapabilityAppsRoute
import com.teckflame.netmeter.feature.privacy.PrivacyRoute
import kotlinx.serialization.Serializable

/** Privacy Monitor (UI-SCR-040). */
@Serializable
data object PrivacyDestination

/** The apps allowed one capability; [capability] is its key ("special:OVERLAY", "permission:CAMERA"). */
@Serializable
internal data class CapabilityAppsDestination(val capability: String) {
    companion object {
        const val CAPABILITY = "capability"
    }
}

fun NavController.navigateToPrivacy() = navigate(PrivacyDestination)

/**
 * Registers Privacy Monitor and its capability lists. An app in a list opens App Security's app detail
 * (UI-SCR-030) through [onOpenApp], which `:app` connects (features never depend on each other).
 */
fun NavGraphBuilder.privacyScreens(navController: NavController, onOpenApp: (packageName: String) -> Unit) {
    composable<PrivacyDestination> {
        PrivacyRoute(
            onNavigateUp = navController::navigateUp,
            onOpenCapability = { navController.navigate(CapabilityAppsDestination(it)) },
        )
    }
    composable<CapabilityAppsDestination> {
        CapabilityAppsRoute(onNavigateUp = navController::navigateUp, onOpenApp = onOpenApp)
    }
}
