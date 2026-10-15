package com.teckflame.netmeter.core.findingui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.teckflame.netmeter.core.domain.model.finding.UserAction

/**
 * One of Android's settings pages (FR-APPSEC-005, V0.5 Plan §8.4, SEC-CTRL-008: documented actions only). Moved
 * from `:feature:appsecurity` in V0.7 step 11: App Security and Security Alerts open the same pages.
 * [forApp] adds the app's `package:` URI. NetMeter changes nothing itself: every action only opens a page.
 */
data class SettingsLink(val action: String, val forApp: Boolean)

private val APP_INFO = SettingsLink(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, forApp = true)

/**
 * The pages to try, in order, for [UserAction]; each list ends with the app's App info, the fallback when a page
 * does not open (TC-V05-014). Device admin has no public settings action, so its findings offer App info (R-05).
 * All eight pages of §8.4 opened on One UI 8 (probe P16).
 */
fun UserAction.links(): List<SettingsLink> = when (this) {
    UserAction.APP_INFO -> listOf(APP_INFO)

    UserAction.ACCESSIBILITY_SETTINGS -> listOf(SettingsLink(Settings.ACTION_ACCESSIBILITY_SETTINGS, false), APP_INFO)

    UserAction.NOTIFICATION_ACCESS_SETTINGS ->
        listOf(SettingsLink(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, false), APP_INFO)

    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS ->
        listOf(SettingsLink(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, true), APP_INFO)

    UserAction.WIFI_SETTINGS -> listOf(SettingsLink(Settings.ACTION_WIFI_SETTINGS, false), APP_INFO)

    // V0.9 step 8: an action inside NetMeter (a confirmation, then the baseline anchor moves); no settings page.
    UserAction.RESET_BASELINE -> emptyList()
}

/** "Open app info" on the app detail screen. */
val appInfoLinks: List<SettingsLink> = UserAction.APP_INFO.links()

fun SettingsLink.intent(packageName: String): Intent =
    if (forApp) Intent(action, Uri.fromParts("package", packageName, null)) else Intent(action)

/**
 * Starts the first of [links] for [packageName] that has an activity. Started directly rather than resolved first,
 * because resolving would need more package visibility (ADR-0013). False if none opened.
 */
fun Context.openFirst(links: List<SettingsLink>, packageName: String): Boolean = links.any { link ->
    try {
        startActivity(link.intent(packageName))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
