package com.teckflame.netmeter.core.findingui.app

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.R

/*
 * Install sources, access, evidence, and actions in words (UI/UX spec §3d, OD-053). Pure functions, JVM-tested.
 */

/** The button label. [UserAction.WIFI_SETTINGS] belongs to Network Security (V0.6); mapped for completeness. */
@StringRes
fun UserAction.labelRes(): Int = when (this) {
    UserAction.APP_INFO -> R.string.feature_appsecurity_action_app_info
    UserAction.ACCESSIBILITY_SETTINGS -> R.string.feature_appsecurity_action_accessibility
    UserAction.NOTIFICATION_ACCESS_SETTINGS -> R.string.feature_appsecurity_action_notification_access
    UserAction.INSTALL_UNKNOWN_APPS_SETTINGS -> R.string.feature_appsecurity_action_install_unknown_apps
    UserAction.WIFI_SETTINGS -> R.string.feature_appsecurity_action_wifi
    UserAction.RESET_BASELINE -> R.string.feature_appsecurity_reset_baseline
}

/**
 * The app's install source in words (OD-053, UI/UX spec §3d). RESTORED and UNKNOWN are never called an app store;
 * the word "sideloaded" is not used.
 */
fun ScannedApp.installSourceText(): UiText {
    val installer = installSource.installerPackage
    return when (installSource.category) {
        InstallSourceCategory.APP_STORE -> STORES[installer]?.let {
            res(R.string.feature_appsecurity_source_store, TextArg.Text(res(it)))
        } ?: res(R.string.feature_appsecurity_source_store_unnamed)

        InstallSourceCategory.PREINSTALLED_OR_OEM -> res(R.string.feature_appsecurity_source_preinstalled)

        InstallSourceCategory.RESTORED -> res(R.string.feature_appsecurity_source_restored)

        InstallSourceCategory.WEB_APP -> BROWSERS[installer]?.let {
            res(R.string.feature_appsecurity_source_web, TextArg.Text(res(it)))
        } ?: res(R.string.feature_appsecurity_source_web_unnamed)

        InstallSourceCategory.SIDELOADED -> fileSourceText()

        InstallSourceCategory.UNKNOWN -> res(R.string.feature_appsecurity_source_unknown)
    }
}

/** "Installed from a file or by another app", with "(from a computer over USB)" for adb or the installer's name. */
private fun ScannedApp.fileSourceText(): UiText {
    val installer = installSource.installerPackage
    val shell = InstallSourceClassifier.SHELL
    return when {
        installer == shell || app.installer.initiatingPackage == shell ->
            res(R.string.feature_appsecurity_source_file_usb)

        installer != null -> res(R.string.feature_appsecurity_source_file_by, TextArg.InstallerName)

        else -> res(R.string.feature_appsecurity_source_file)
    }
}

/** Names of the stores on the classifier's list (rule-set version 1). */
private val STORES = mapOf(
    "com.android.vending" to R.string.feature_appsecurity_store_google_play,
    "com.sec.android.app.samsungapps" to R.string.feature_appsecurity_store_galaxy_store,
    "com.amazon.venezia" to R.string.feature_appsecurity_store_amazon,
    "com.huawei.appmarket" to R.string.feature_appsecurity_store_appgallery,
    "org.fdroid.fdroid" to R.string.feature_appsecurity_store_fdroid,
)

/** Names of the browsers on the classifier's list. */
private val BROWSERS = mapOf(
    "com.android.chrome" to R.string.feature_appsecurity_browser_chrome,
    "com.chrome.beta" to R.string.feature_appsecurity_browser_chrome_beta,
    "com.sec.android.app.sbrowser" to R.string.feature_appsecurity_browser_samsung,
    "com.microsoft.emmx" to R.string.feature_appsecurity_browser_edge,
    "org.mozilla.firefox" to R.string.feature_appsecurity_browser_firefox,
)

@StringRes
fun SpecialAccess.nameRes(): Int = when (this) {
    SpecialAccess.ACCESSIBILITY -> R.string.feature_appsecurity_access_accessibility
    SpecialAccess.NOTIFICATION_ACCESS -> R.string.feature_appsecurity_access_notifications
    SpecialAccess.DEVICE_ADMIN -> R.string.feature_appsecurity_access_device_admin
    SpecialAccess.VPN_SERVICE -> R.string.feature_appsecurity_access_vpn
    SpecialAccess.USAGE_ACCESS -> R.string.feature_appsecurity_access_usage
    SpecialAccess.OVERLAY -> R.string.feature_appsecurity_access_overlay
    SpecialAccess.INSTALL_UNKNOWN_APPS -> R.string.feature_appsecurity_access_install
    SpecialAccess.UNRESTRICTED_BATTERY -> R.string.feature_appsecurity_access_battery
}

/**
 * A special access that is on, in words: accessibility, notification access, and device admin are "turned on"
 * (NetMeter reads the setting, not whether the app is running; probe P12); app-op accesses are "allowed".
 */
fun SpecialAccess.onText(): UiText = when (this) {
    SpecialAccess.VPN_SERVICE -> res(R.string.feature_appsecurity_offers_vpn)

    SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS, SpecialAccess.DEVICE_ADMIN -> res(
        R.string.feature_appsecurity_access_line,
        TextArg.Text(res(nameRes())),
        TextArg.Text(res(R.string.feature_appsecurity_turned_on)),
    )

    else -> res(
        R.string.feature_appsecurity_access_line,
        TextArg.Text(res(nameRes())),
        TextArg.Text(res(R.string.feature_appsecurity_allowed)),
    )
}

/** Names of the runtime-permission groups (OD-048); the JVM test checks that every group has one. */
private val PERMISSION_GROUP_NAMES = mapOf(
    PermissionGroup.CAMERA to R.string.feature_appsecurity_permission_camera,
    PermissionGroup.MICROPHONE to R.string.feature_appsecurity_permission_microphone,
    PermissionGroup.LOCATION to R.string.feature_appsecurity_permission_location,
    PermissionGroup.BACKGROUND_LOCATION to R.string.feature_appsecurity_permission_background_location,
    PermissionGroup.CONTACTS to R.string.feature_appsecurity_permission_contacts,
    PermissionGroup.SMS to R.string.feature_appsecurity_permission_sms,
    PermissionGroup.CALL_LOGS to R.string.feature_appsecurity_permission_call_logs,
    PermissionGroup.PHONE to R.string.feature_appsecurity_permission_phone,
    PermissionGroup.CALENDAR to R.string.feature_appsecurity_permission_calendar,
    PermissionGroup.NEARBY_DEVICES to R.string.feature_appsecurity_permission_nearby,
    PermissionGroup.PHYSICAL_ACTIVITY to R.string.feature_appsecurity_permission_activity,
    PermissionGroup.BODY_SENSORS to R.string.feature_appsecurity_permission_sensors,
    PermissionGroup.PHOTOS_AND_VIDEOS to R.string.feature_appsecurity_permission_photos,
    PermissionGroup.MUSIC_AND_AUDIO to R.string.feature_appsecurity_permission_audio,
    PermissionGroup.FILES to R.string.feature_appsecurity_permission_files,
    PermissionGroup.NOTIFICATIONS to R.string.feature_appsecurity_permission_notifications,
)

@StringRes
fun PermissionGroup.nameRes(): Int = PERMISSION_GROUP_NAMES.getValue(this)

/** One evidence item in words (FR-PRIVACY-007): what was found, from the app's current scan. */
fun EvidenceItem.text(app: ScannedApp): UiText = when (kind) {
    EvidenceKind.SPECIAL_ACCESS_ENABLED ->
        detail["access"]?.let { name -> SpecialAccess.entries.firstOrNull { it.name == name } }?.onText()
            ?: res(R.string.feature_appsecurity_evidence_permission)

    EvidenceKind.INSTALL_SOURCE -> app.installSourceText()

    EvidenceKind.TARGET_SDK ->
        res(R.string.feature_appsecurity_evidence_target_sdk, TextArg.Plain(detail["targetSdk"].orEmpty()))

    EvidenceKind.DEBUGGABLE -> res(R.string.feature_appsecurity_evidence_debuggable)

    EvidenceKind.MONITORING_TOOL_DECLARED ->
        res(R.string.feature_appsecurity_evidence_monitoring, TextArg.Text(res(monitoringKind(detail["value"]))))

    EvidenceKind.PERMISSION_GRANTED -> permissionText(detail["group"])

    // Network evidence (V0.6) belongs to Network Security findings, never to an app's; kept for a complete mapping.
    EvidenceKind.WIFI_SECURITY_TYPE,
    EvidenceKind.CAPTIVE_PORTAL,
    EvidenceKind.HTTP_PROXY,
    -> res(R.string.feature_appsecurity_evidence_network)

    // V0.7 correlation evidence (C-01, C-02; step 10): the behaviour, and the capability and behaviour together.
    // V0.9 step 8: B-01's item compares the app with its own usual amount (`comparison=ownBaseline`); no number.
    EvidenceKind.BACKGROUND_DATA -> if (detail["comparison"] == "ownBaseline") {
        res(R.string.core_findingui_evidence_baseline)
    } else {
        res(R.string.core_findingui_evidence_background_data)
    }

    EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION ->
        res(R.string.core_findingui_evidence_correlation, TextArg.Text(res(capabilityName(detail["capability"]))))
}

/**
 * Where an evidence item came from ("Android accessibility settings"). The three network sources belong to Network
 * Security findings (V0.6), never to an app's; mapped for completeness. V0.7: NetMeter's stored history, copied from
 * Android's network statistics, appears only in correlation findings, which stay out of every screen until step 10
 * (`CorrelationDisplay`).
 */
@StringRes
fun EvidenceSource.nameRes(): Int = when (this) {
    EvidenceSource.PACKAGE_MANAGER -> R.string.feature_appsecurity_source_package_manager
    EvidenceSource.APP_OPS -> R.string.feature_appsecurity_source_app_ops
    EvidenceSource.ACCESSIBILITY_SETTING -> R.string.feature_appsecurity_source_accessibility
    EvidenceSource.NOTIFICATION_LISTENER_SETTING -> R.string.feature_appsecurity_source_notification_access
    EvidenceSource.DEVICE_POLICY -> R.string.feature_appsecurity_source_device_policy
    EvidenceSource.POWER_MANAGER -> R.string.feature_appsecurity_source_power
    EvidenceSource.WIFI_INFO -> R.string.feature_appsecurity_source_network
    EvidenceSource.NETWORK_CAPABILITIES -> R.string.feature_appsecurity_source_network
    EvidenceSource.LINK_PROPERTIES -> R.string.feature_appsecurity_source_network
    EvidenceSource.NETWORK_STATS_HISTORY -> R.string.core_findingui_source_usage_history
}

private val ALLOWED = TextArg.Text(res(R.string.feature_appsecurity_allowed))

/** The capability a correlation evidence item names (`capability` detail of C-01 and C-02). */
@StringRes
private fun capabilityName(capability: String?): Int = when (capability) {
    "accessibility" -> R.string.feature_appsecurity_access_accessibility
    "microphone" -> R.string.feature_appsecurity_permission_microphone
    "camera" -> R.string.feature_appsecurity_permission_camera
    else -> R.string.core_findingui_capability_both
}

/** A granted permission group (C-02's evidence, `group` detail) as "Microphone: allowed"; else the generic text. */
private fun permissionText(group: String?): UiText = PermissionGroup.entries.firstOrNull { it.name == group }
    ?.let { res(R.string.feature_appsecurity_access_line, TextArg.Text(res(it.nameRes())), ALLOWED) }
    ?: res(R.string.feature_appsecurity_evidence_permission)
