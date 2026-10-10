package com.teckflame.netmeter.feature.privacy

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess

/*
 * Capabilities in words and their Android settings pages (UI-SCR-040, V0.5 Plan §8.4). Pure lookups, JVM-tested.
 */

/** The capability's name ("Accessibility", "Camera"). */
@StringRes
internal fun Capability.nameRes(): Int = when (this) {
    is Capability.Special -> SPECIAL_NAMES.getValue(access)
    is Capability.Permission -> PERMISSION_NAMES.getValue(group)
}

/** What the capability's list shows (accessibility and notification access are "turned on", never "running"). */
@StringRes
internal fun Capability.aboutRes(): Int = when (this) {
    is Capability.Special -> SPECIAL_ABOUT.getValue(access)
    is Capability.Permission -> R.string.feature_privacy_about_permission
}

/**
 * Android's page for the capability (plan §8.4), with Android's list of apps as the fallback when it does not open
 * (each app's App info is there). Empty when Android has no public page: device admin and the permission groups;
 * their apps open NetMeter's app detail, which has "Open app info". The pages open on One UI 8 (probe P16).
 */
internal fun Capability.settingsActions(): List<String> {
    val page = (this as? Capability.Special)?.let { SPECIAL_PAGES[it.access] } ?: return emptyList()
    return listOf(page, Settings.ACTION_APPLICATION_SETTINGS)
}

/** The label of the capability's settings button, or null when it has no page. */
@StringRes
internal fun Capability.openRes(): Int? = (this as? Capability.Special)?.let { SPECIAL_OPEN[it.access] }

/** Starts the first of [actions] that has an activity; documented actions only (SEC-CTRL-008). */
internal fun Context.openFirst(actions: List<String>): Boolean = actions.any { action ->
    try {
        startActivity(Intent(action))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private val SPECIAL_NAMES = mapOf(
    SpecialAccess.ACCESSIBILITY to R.string.feature_privacy_access_accessibility,
    SpecialAccess.NOTIFICATION_ACCESS to R.string.feature_privacy_access_notifications,
    SpecialAccess.DEVICE_ADMIN to R.string.feature_privacy_access_device_admin,
    SpecialAccess.VPN_SERVICE to R.string.feature_privacy_access_vpn,
    SpecialAccess.USAGE_ACCESS to R.string.feature_privacy_access_usage,
    SpecialAccess.OVERLAY to R.string.feature_privacy_access_overlay,
    SpecialAccess.INSTALL_UNKNOWN_APPS to R.string.feature_privacy_access_install,
    SpecialAccess.UNRESTRICTED_BATTERY to R.string.feature_privacy_access_battery,
)

private val SPECIAL_ABOUT = mapOf(
    SpecialAccess.ACCESSIBILITY to R.string.feature_privacy_about_accessibility,
    SpecialAccess.NOTIFICATION_ACCESS to R.string.feature_privacy_about_notifications,
    SpecialAccess.DEVICE_ADMIN to R.string.feature_privacy_about_device_admin,
    SpecialAccess.VPN_SERVICE to R.string.feature_privacy_about_vpn,
    SpecialAccess.USAGE_ACCESS to R.string.feature_privacy_about_usage,
    SpecialAccess.OVERLAY to R.string.feature_privacy_about_overlay,
    SpecialAccess.INSTALL_UNKNOWN_APPS to R.string.feature_privacy_about_install,
    SpecialAccess.UNRESTRICTED_BATTERY to R.string.feature_privacy_about_battery,
)

private val SPECIAL_PAGES = mapOf(
    SpecialAccess.ACCESSIBILITY to Settings.ACTION_ACCESSIBILITY_SETTINGS,
    SpecialAccess.NOTIFICATION_ACCESS to Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
    SpecialAccess.VPN_SERVICE to Settings.ACTION_VPN_SETTINGS,
    SpecialAccess.USAGE_ACCESS to Settings.ACTION_USAGE_ACCESS_SETTINGS,
    SpecialAccess.OVERLAY to Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
    SpecialAccess.INSTALL_UNKNOWN_APPS to Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
    SpecialAccess.UNRESTRICTED_BATTERY to Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
)

private val SPECIAL_OPEN = mapOf(
    SpecialAccess.ACCESSIBILITY to R.string.feature_privacy_open_accessibility,
    SpecialAccess.NOTIFICATION_ACCESS to R.string.feature_privacy_open_notifications,
    SpecialAccess.VPN_SERVICE to R.string.feature_privacy_open_vpn,
    SpecialAccess.USAGE_ACCESS to R.string.feature_privacy_open_usage,
    SpecialAccess.OVERLAY to R.string.feature_privacy_open_overlay,
    SpecialAccess.INSTALL_UNKNOWN_APPS to R.string.feature_privacy_open_install,
    SpecialAccess.UNRESTRICTED_BATTERY to R.string.feature_privacy_open_battery,
)

private val PERMISSION_NAMES = mapOf(
    PermissionGroup.CAMERA to R.string.feature_privacy_permission_camera,
    PermissionGroup.MICROPHONE to R.string.feature_privacy_permission_microphone,
    PermissionGroup.LOCATION to R.string.feature_privacy_permission_location,
    PermissionGroup.BACKGROUND_LOCATION to R.string.feature_privacy_permission_background_location,
    PermissionGroup.CONTACTS to R.string.feature_privacy_permission_contacts,
    PermissionGroup.SMS to R.string.feature_privacy_permission_sms,
    PermissionGroup.CALL_LOGS to R.string.feature_privacy_permission_call_logs,
    PermissionGroup.PHONE to R.string.feature_privacy_permission_phone,
    PermissionGroup.CALENDAR to R.string.feature_privacy_permission_calendar,
    PermissionGroup.NEARBY_DEVICES to R.string.feature_privacy_permission_nearby,
    PermissionGroup.PHYSICAL_ACTIVITY to R.string.feature_privacy_permission_activity,
    PermissionGroup.BODY_SENSORS to R.string.feature_privacy_permission_sensors,
    PermissionGroup.PHOTOS_AND_VIDEOS to R.string.feature_privacy_permission_photos,
    PermissionGroup.MUSIC_AND_AUDIO to R.string.feature_privacy_permission_audio,
    PermissionGroup.FILES to R.string.feature_privacy_permission_files,
    PermissionGroup.NOTIFICATIONS to R.string.feature_privacy_permission_notifications,
)
