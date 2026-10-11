package com.teckflame.netmeter.feature.networksecurity

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.teckflame.netmeter.core.domain.model.finding.UserAction

/**
 * One of Android's settings pages (SEC-CTRL-008: documented actions only), as on App Security. [forApp] adds
 * NetMeter's own `package:` URI. NetMeter changes nothing itself: an action only opens a page.
 */
internal data class SettingsLink(val action: String, val forApp: Boolean)

private val APP_INFO = SettingsLink(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, forApp = true)

/**
 * The pages to try, in order: Wi-Fi settings, then App info as the last fallback (the V0.5 pattern, TC-V05-014).
 * The app actions are App Security's and never occur here.
 */
internal fun UserAction.links(): List<SettingsLink> = when (this) {
    UserAction.WIFI_SETTINGS -> listOf(SettingsLink(Settings.ACTION_WIFI_SETTINGS, false), APP_INFO)

    UserAction.APP_INFO,
    UserAction.ACCESSIBILITY_SETTINGS,
    UserAction.NOTIFICATION_ACCESS_SETTINGS,
    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS,
    -> listOf(APP_INFO)
}

internal fun SettingsLink.intent(packageName: String): Intent =
    if (forApp) Intent(action, Uri.fromParts("package", packageName, null)) else Intent(action)

/** Starts the first of [links] that has an activity, started directly as on App Security; false if none opened. */
internal fun Context.openFirst(links: List<SettingsLink>): Boolean = links.any { link ->
    try {
        startActivity(link.intent(packageName))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
