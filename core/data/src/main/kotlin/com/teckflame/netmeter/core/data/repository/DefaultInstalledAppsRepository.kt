package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.RawAppPackage
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/**
 * The installed apps NetMeter can see, read at each call (FR-APPSEC-001, -002; OD-042, OD-047; V0.5 Plan §2).
 *
 * - **On demand only:** nothing is read at construction, cached, scheduled, or observed; there is no receiver
 *   (NFR-BATTERY-001, TC-V03-011). Each call runs on the injected I/O dispatcher and stops between packages when
 *   cancelled.
 * - Returns every visible package, including Android's core components and NetMeter itself: the scan use case
 *   leaves out UIDs below 10 000 and counts them, and never evaluates NetMeter (decided 2026-10-09, V0.5 step 5).
 * - The install source is read raw per API level and classified only by the domain's `InstallSourceClassifier`.
 * - A special access Android does not let NetMeter read is `NOT_AVAILABLE`, never guessed. Nothing is logged.
 */
internal class DefaultInstalledAppsRepository @Inject constructor(
    private val packages: PackageInventorySource,
    private val access: SpecialAccessSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : InstalledAppsRepository {
    override val ownPackageName: String get() = packages.ownPackageName

    override suspend fun installedApps(): List<InstalledApp> = withContext(ioDispatcher) {
        val raw = packages.packageNames().mapNotNull { name ->
            ensureActive()
            packages.appPackage(name)
        }
        val preinstalled = raw.associate { it.packageName to AppSecurityMappers.isPreinstalled(it.flags) }
        val accessibility = access.enabledAccessibilityServices().map(AppSecurityMappers::packagesInComponentList)
        val listeners = access.enabledNotificationListeners().map(AppSecurityMappers::packagesInComponentList)
        val admins = access.activeAdminPackages()
        val vpn = access.vpnServicePackages()
        raw.map { app ->
            ensureActive()
            val special = mapOf(
                SpecialAccess.ACCESSIBILITY to AppSecurityMappers.membership(accessibility, app.packageName),
                SpecialAccess.NOTIFICATION_ACCESS to AppSecurityMappers.membership(listeners, app.packageName),
                SpecialAccess.DEVICE_ADMIN to AppSecurityMappers.membership(admins, app.packageName),
                SpecialAccess.VPN_SERVICE to AppSecurityMappers.membership(vpn, app.packageName),
            ) + appOps(app)
            val installer = AppSecurityMappers.installerInfo(packages.installSource(app.packageName), preinstalled)
            app.toInstalledApp(special, installer)
        }
    }

    /** Usage Access, overlay, install unknown apps (effective app-op modes) and battery exemption (probe P12). */
    private fun appOps(app: RawAppPackage): Map<SpecialAccess, AccessState> = mapOf(
        SpecialAccess.USAGE_ACCESS to AppSecurityMappers.opAccess(
            access.opMode(OP_GET_USAGE_STATS, app.uid, app.packageName),
            permissionGranted = PERMISSION_USAGE_STATS in app.grantedPermissions,
            defaultFollowsPermission = true,
        ),
        SpecialAccess.OVERLAY to AppSecurityMappers.opAccess(
            access.opMode(OP_SYSTEM_ALERT_WINDOW, app.uid, app.packageName),
            permissionGranted = PERMISSION_SYSTEM_ALERT_WINDOW in app.grantedPermissions,
            defaultFollowsPermission = true,
        ),
        SpecialAccess.INSTALL_UNKNOWN_APPS to AppSecurityMappers.opAccess(
            access.opMode(OP_REQUEST_INSTALL_PACKAGES, app.uid, app.packageName),
            permissionGranted = false,
            defaultFollowsPermission = false,
        ),
        SpecialAccess.UNRESTRICTED_BATTERY to AppSecurityMappers.booleanAccess(access.batteryExempt(app.packageName)),
    )

    private fun RawAppPackage.toInstalledApp(special: Map<SpecialAccess, AccessState>, installer: InstallerInfo) =
        InstalledApp(
            packageName = packageName,
            uid = uid,
            preinstalled = AppSecurityMappers.isPreinstalled(flags),
            installer = installer,
            signerDigests = AppSecurityMappers.signerDigests(signingCertificates),
            targetSdk = targetSdk,
            debuggable = AppSecurityMappers.isDebuggable(flags),
            grantedPermissions = grantedPermissions,
            specialAccess = special,
            monitoringTool = monitoringTool,
            firstInstalled = firstInstallTime.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            lastUpdated = lastUpdateTime.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
        )

    internal companion object {
        /** `AppOpsManager.OPSTR_GET_USAGE_STATS`, `OPSTR_SYSTEM_ALERT_WINDOW` (public, API 21 and 23). */
        const val OP_GET_USAGE_STATS = "android:get_usage_stats"
        const val OP_SYSTEM_ALERT_WINDOW = "android:system_alert_window"

        /** No public `OPSTR_` constant (V0.5 Plan [A1]); the internal name is accepted (probe P12, 0 errors). */
        const val OP_REQUEST_INSTALL_PACKAGES = "android:request_install_packages"

        const val PERMISSION_USAGE_STATS = "android.permission.PACKAGE_USAGE_STATS"
        const val PERMISSION_SYSTEM_ALERT_WINDOW = "android.permission.SYSTEM_ALERT_WINDOW"
    }
}
