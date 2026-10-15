package com.teckflame.netmeter.feature.networksecurity

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.teckflame.netmeter.core.domain.model.finding.UserAction

/**
 * One of Android's settings pages, by its documented action (SEC-CTRL-008). NetMeter changes nothing itself: an
 * action only opens a page. Network findings have no app, so no page here is an app's App info (never NetMeter's own;
 * step 7b reviewer decision). App Security keeps its own links with the App info fallback.
 */
internal data class SettingsLink(val action: String)

/** Android's main Settings page, the last fallback. */
private val MAIN_SETTINGS = SettingsLink(Settings.ACTION_SETTINGS)

/**
 * The pages to try, in order: Wi-Fi settings, then Android's network settings, then the main Settings page. The app
 * actions are App Security's and never occur on this screen; they would open the main Settings page.
 */
internal fun UserAction.links(): List<SettingsLink> = when (this) {
    UserAction.WIFI_SETTINGS -> listOf(
        SettingsLink(Settings.ACTION_WIFI_SETTINGS),
        SettingsLink(Settings.ACTION_WIRELESS_SETTINGS),
        MAIN_SETTINGS,
    )

    UserAction.APP_INFO,
    UserAction.ACCESSIBILITY_SETTINGS,
    UserAction.NOTIFICATION_ACCESS_SETTINGS,
    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS,
    UserAction.RESET_BASELINE,
    -> listOf(MAIN_SETTINGS)
}

/**
 * Starts the first of [links] that has an activity, started directly as on App Security (resolving first would need
 * more package visibility, ADR-0013). False if none opened.
 */
internal fun Context.openFirst(links: List<SettingsLink>): Boolean = openFirst(links) { link ->
    try {
        startActivity(Intent(link.action))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** The fallback order, JVM-testable: tries [open] on each link in turn and stops at the first that opens. */
internal fun openFirst(links: List<SettingsLink>, open: (SettingsLink) -> Boolean): Boolean = links.any(open)
