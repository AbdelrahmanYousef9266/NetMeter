package com.teckflame.netmeter.core.domain.model.appsecurity

import java.time.Instant

/*
 * App-security inventory (FR-APPSEC-001, -002; V0.5 Plan §2; ADR-0015; OD-042). Read at each scan, held in memory
 * only, never logged or stored (PRIV-CTRL-014). No user-facing text: an app's label is looked up at display time by
 * its package name, as in V0.3/V0.4.
 */

/** Android's first UID for installed apps (`Process.FIRST_APPLICATION_UID`): lower UIDs are Android's core. */
const val FIRST_APPLICATION_UID = 10_000

/** A special access an app can hold (FR-APPSEC-002, FR-PRIVACY-001). */
enum class SpecialAccess {
    /**
     * An accessibility service **turned on** in Settings, read from `Settings.Secure`
     * `enabled_accessibility_services`. Never the running list: `AccessibilityManager` lists only services whose app
     * is running (probe P12, 2026-10-09). The UI says "turned on", never "running".
     */
    ACCESSIBILITY,

    /** Notification access turned on (`Settings.Secure` `enabled_notification_listeners`). */
    NOTIFICATION_ACCESS,

    /** An active device administrator (`DevicePolicyManager.getActiveAdmins`). */
    DEVICE_ADMIN,

    /** The app offers a VPN service. Which VPN is active cannot be attributed (observability matrix). */
    VPN_SERVICE,

    /** Usage Access (effective app-op mode). */
    USAGE_ACCESS,

    /** Display over other apps (effective app-op mode). */
    OVERLAY,

    /** Allowed to install other apps (internal app-op name; probe P12). */
    INSTALL_UNKNOWN_APPS,

    /** Exempt from battery optimisation ("Unrestricted" battery use). */
    UNRESTRICTED_BATTERY,
}

/** The state of one special access; [NOT_AVAILABLE] when Android did not let NetMeter read it (NFR-COMPAT-004). */
enum class AccessState {
    ON,
    OFF,
    NOT_AVAILABLE,

    /**
     * Android's stored app-op setting is "default" and the app holds the matching permission (Usage Access,
     * overlay); Android's own rule then allows the access. **Counts as allowed** (OD-054, decided 2026-10-10: the 5
     * user-installed apps in this state on the reference phone were all shown as allowed in Android's Settings).
     * Kept as its own state so the rule stays traceable; [InstalledApp.isOn] is true for it. Install unknown apps
     * never has this state: "default" stays OFF there.
     */
    DEFAULT_WITH_PERMISSION,
}

/** Android's package source (API 33+ `InstallSourceInfo.getPackageSource()`); null below API 33. */
enum class PackageSource { UNSPECIFIED, OTHER, STORE, LOCAL_FILE, DOWNLOADED_FILE }

/**
 * The raw installer inputs the classifier needs (V0.5 Plan §2 row 12). [installerPreinstalled] is whether the
 * installing package is itself pre-installed: null when there is no installer or it is not visible to NetMeter.
 */
data class InstallerInfo(
    val installingPackage: String?,
    val initiatingPackage: String? = null,
    val packageSource: PackageSource? = null,
    val installerPreinstalled: Boolean? = null,
)

/** One installed app as the scanner reads it (V0.5 Plan §2, rows 1-20 except exported components). */
data class InstalledApp(
    val packageName: String,
    val uid: Int,
    val preinstalled: Boolean,
    val installer: InstallerInfo,
    /** SHA-256 digests (lowercase hex) of the current signing certificates. */
    val signerDigests: List<String>,
    val targetSdk: Int,
    val debuggable: Boolean,
    /** Granted permissions, as Android names them (`android.permission.CAMERA`). */
    val grantedPermissions: Set<String>,
    val specialAccess: Map<SpecialAccess, AccessState>,
    /** The `isMonitoringTool` meta-data value, if the app declares it in `<application>` (probe P14). */
    val monitoringTool: String?,
    val firstInstalled: Instant?,
    val lastUpdated: Instant?,
    /**
     * V0.7 (plan §3.3): the app shares its user ID with other packages (`PackageInfo.sharedUserId` is set). Its stored
     * history may include another app's traffic, so the correlation rules never match it. Only whether one is set
     * is kept, never the ID itself; the repository always reads it, fixtures default to false.
     */
    val sharedUid: Boolean = false,
) {
    fun access(access: SpecialAccess): AccessState = specialAccess[access] ?: AccessState.NOT_AVAILABLE

    /** Whether the app holds [access]: ON, or allowed through "default" with the permission (OD-054). */
    fun isOn(access: SpecialAccess): Boolean =
        access(access).let { it == AccessState.ON || it == AccessState.DEFAULT_WITH_PERMISSION }

    /** One value for all current signers, independent of order; part of what a finding mark is tied to (OD-046). */
    val signerDigest: String get() = signerDigests.sorted().joinToString(",")

    /** Android's own core components (UID below 10 000): left out of every list (decided 2026-10-09). */
    val isCoreComponent: Boolean get() = uid < FIRST_APPLICATION_UID
}

/** Install-source categories (OD-053, V0.5 Plan §4.1). Only [SIDELOADED] counts as "not from an app store". */
enum class InstallSourceCategory {
    APP_STORE,
    PREINSTALLED_OR_OEM,

    /** Restored by a backup or transfer app; the original source is unknown. Never treated as an app store. */
    RESTORED,
    WEB_APP,
    SIDELOADED,

    /** No, hidden, or unresolvable installer. Never treated as an app store or as sideloaded. */
    UNKNOWN,
}

/** An app's install source: its category and, when known, the installer (for "Installed from {store}"). */
data class InstallSource(val category: InstallSourceCategory, val installerPackage: String?)

/**
 * Runtime-permission groups of the capability view (FR-PRIVACY-001, OD-048), with the Android permissions each
 * group covers. A group is shown for an app when any of its permissions is granted.
 */
enum class PermissionGroup(val permissions: Set<String>) {
    CAMERA(android("CAMERA")),
    MICROPHONE(android("RECORD_AUDIO")),
    LOCATION(android("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION")),
    BACKGROUND_LOCATION(android("ACCESS_BACKGROUND_LOCATION")),
    CONTACTS(android("READ_CONTACTS", "WRITE_CONTACTS")),
    SMS(android("READ_SMS", "RECEIVE_SMS", "SEND_SMS", "RECEIVE_MMS", "RECEIVE_WAP_PUSH")),
    CALL_LOGS(android("READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS")),
    PHONE(android("READ_PHONE_STATE", "READ_PHONE_NUMBERS", "CALL_PHONE", "ANSWER_PHONE_CALLS", "ADD_VOICEMAIL")),
    CALENDAR(android("READ_CALENDAR", "WRITE_CALENDAR")),
    NEARBY_DEVICES(
        android("BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES", "UWB_RANGING"),
    ),
    PHYSICAL_ACTIVITY(android("ACTIVITY_RECOGNITION")),
    BODY_SENSORS(android("BODY_SENSORS", "BODY_SENSORS_BACKGROUND")),
    PHOTOS_AND_VIDEOS(android("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_VISUAL_USER_SELECTED")),
    MUSIC_AND_AUDIO(android("READ_MEDIA_AUDIO")),
    FILES(android("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE")),
    NOTIFICATIONS(android("POST_NOTIFICATIONS")),
}

private fun android(vararg names: String): Set<String> = names.map { "android.permission.$it" }.toSet()
