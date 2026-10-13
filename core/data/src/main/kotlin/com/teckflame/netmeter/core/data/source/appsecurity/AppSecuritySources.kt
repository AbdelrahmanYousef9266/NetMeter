package com.teckflame.netmeter.core.data.source.appsecurity

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Installed packages as `PackageManager` shows them to NetMeter (FR-APPSEC-001; visibility through the launcher and
 * the four targeted `<queries>` intents, OD-041 b, ADR-0015). Read on demand only; nothing is cached or logged.
 */
internal interface PackageInventorySource {
    val ownPackageName: String

    /**
     * Every visible package with its UID and flags, from one list call (probe P11: 573 on the reference phone, 177
     * of 182 user-installed apps).
     */
    fun packages(): List<ListedPackage>

    /** One package's fields, or null if it was removed since [packageNames]. */
    fun appPackage(packageName: String): RawAppPackage?

    /** The install-source reading for the running API level (probe P13), or null if Android refuses it. */
    fun installSource(packageName: String): RawInstallSource?
}

/**
 * Special access as Android exposes it to NetMeter (FR-APPSEC-002; probe P12, 2026-10-09, 0 errors in 573
 * packages). Each read is a [Result]: a failure becomes `NOT_AVAILABLE`, never a guess (NFR-COMPAT-004).
 */
internal interface SpecialAccessSource {
    /**
     * Accessibility services **turned on**: `Settings.Secure` `enabled_accessibility_services`. Never the running list
     * (`AccessibilityManager.getEnabledAccessibilityServiceList` is empty while the service's app is stopped, P12).
     */
    fun enabledAccessibilityServices(): Result<String?>

    /** Notification access turned on: `Settings.Secure` `enabled_notification_listeners` (P12). */
    fun enabledNotificationListeners(): Result<String?>

    /** Packages with an active device admin: `DevicePolicyManager.getActiveAdmins` (P12). */
    fun activeAdminPackages(): Result<Set<String>>

    /** Packages offering a VPN service protected by `BIND_VPN_SERVICE` (observability matrix, Confirmed). */
    fun vpnServicePackages(): Result<Set<String>>

    /** The effective app-op mode of [op] for another package (P12: no permission needed, 0 errors). */
    fun opMode(op: String, uid: Int, packageName: String): Result<Int>

    /** `PowerManager.isIgnoringBatteryOptimizations` (P12: matched the whitelist for 573 of 573). */
    fun batteryExempt(packageName: String): Result<Boolean>
}

@SuppressLint("QueryPermissionsNeeded") // Visibility is the approved <queries> set (OD-041 b); no QUERY_ALL_PACKAGES.
internal class AndroidPackageInventorySource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PackageInventorySource {
    private val packageManager: PackageManager get() = context.packageManager

    override val ownPackageName: String get() = context.packageName

    override fun packages(): List<ListedPackage> = installedPackages().map { info ->
        ListedPackage(info.packageName, info.applicationInfo?.uid ?: -1, info.applicationInfo?.flags ?: 0)
    }

    override fun appPackage(packageName: String): RawAppPackage? = try {
        packageInfo(packageName).toRaw()
    } catch (_: PackageManager.NameNotFoundException) {
        null // Removed since the list was read.
    }

    /** API 29: installer only; API 30+: `getInstallSourceInfo`; API 33+: also the package source (probe P13). */
    override fun installSource(packageName: String): RawInstallSource? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val info = packageManager.getInstallSourceInfo(packageName)
            val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) info.packageSource else null
            RawInstallSource(Build.VERSION.SDK_INT, info.installingPackageName, info.initiatingPackageName, source)
        } else {
            @Suppress("DEPRECATION") // The only installer API on API 29; replaced by getInstallSourceInfo on API 30.
            RawInstallSource(Build.VERSION.SDK_INT, packageManager.getInstallerPackageName(packageName), null, null)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun installedPackages(): List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION") // The flags overload exists from API 33.
        packageManager.getInstalledPackages(0)
    }

    /** Per package, the fastest style in probe P15 (warm median 27 ms for 573 packages). */
    private fun packageInfo(name: String): PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(FLAGS.toLong()))
    } else {
        @Suppress("DEPRECATION") // The flags overload exists from API 33.
        packageManager.getPackageInfo(name, FLAGS)
    }

    private fun PackageInfo.toRaw(): RawAppPackage {
        val app = applicationInfo
        val requested = requestedPermissions.orEmpty()
        val requestedFlags = requestedPermissionsFlags ?: IntArray(0)
        val granted = requested.filterIndexed { index, _ ->
            requestedFlags.getOrElse(index) { 0 } and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
        }.toSet()
        return RawAppPackage(
            packageName = packageName,
            uid = app?.uid ?: -1,
            flags = app?.flags ?: 0,
            targetSdk = app?.targetSdkVersion ?: 0,
            grantedPermissions = granted,
            signingCertificates = signingInfo?.apkContentsSigners.orEmpty().map { it.toByteArray() },
            firstInstallTime = firstInstallTime,
            lastUpdateTime = lastUpdateTime,
            monitoringTool = app?.metaData?.getString(MONITORING_TOOL_KEY),
            requestedPermissions = requested.toSet(),
            sharedUid = hasSharedUserId(),
        )
    }

    /**
     * Whether the app shares its user ID (V0.7 plan §3.3). `sharedUserId` is deprecated from API 33 (shared user IDs
     * are discouraged for new apps) but still set for apps that declare one, and it is the only public signal on
     * API 29-36; no permission is needed. Only whether it is set is kept, never the ID.
     */
    @Suppress("DEPRECATION")
    private fun PackageInfo.hasSharedUserId(): Boolean = sharedUserId != null

    private companion object {
        const val FLAGS = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_SIGNING_CERTIFICATES or
            PackageManager.GET_META_DATA

        /** Play's monitoring-app flag (V0.5 Plan [G3]); readable in `<application>` only (probe P14). */
        const val MONITORING_TOOL_KEY = "isMonitoringTool"
    }
}

@SuppressLint("QueryPermissionsNeeded") // Visibility is the approved <queries> set (OD-041 b); no QUERY_ALL_PACKAGES.
internal class AndroidSpecialAccessSource @Inject constructor(@param:ApplicationContext private val context: Context) :
    SpecialAccessSource {
    override fun enabledAccessibilityServices(): Result<String?> = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    }

    override fun enabledNotificationListeners(): Result<String?> = runCatching {
        Settings.Secure.getString(context.contentResolver, ENABLED_NOTIFICATION_LISTENERS)
    }

    override fun activeAdminPackages(): Result<Set<String>> = runCatching {
        context.getSystemService(DevicePolicyManager::class.java).activeAdmins.orEmpty().map { it.packageName }.toSet()
    }

    override fun vpnServicePackages(): Result<Set<String>> = runCatching {
        val intent = Intent(VpnService.SERVICE_INTERFACE)
        val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") // The flags overload exists from API 33.
            context.packageManager.queryIntentServices(intent, 0)
        }
        services.filter { it.serviceInfo.permission == android.Manifest.permission.BIND_VPN_SERVICE }
            .map { it.serviceInfo.packageName }
            .toSet()
    }

    override fun opMode(op: String, uid: Int, packageName: String): Result<Int> = runCatching {
        context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(op, uid, packageName)
    }

    override fun batteryExempt(packageName: String): Result<Boolean> = runCatching {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    }

    private companion object {
        /** No public constant; readable by an app targeting API 36 (probe P12). */
        const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"
    }
}
