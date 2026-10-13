package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.RawAppPackage
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.FIRST_APPLICATION_UID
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
 * - Android's core components (UID below 10 000) are left out **before** their per-package reads and only
 *   counted ([inventory], V0.5 step 13b, RISK-050); NetMeter itself is returned, and the scan never evaluates it.
 * - App-ops (Usage Access, overlay, install unknown apps) are read only for apps that request the matching
 *   permission ([appOps]); for the others the result is OFF without a read, as explained there.
 * - The install source is read raw per API level and classified only by the domain's `InstallSourceClassifier`.
 * - A special access Android does not let NetMeter read is `NOT_AVAILABLE`, never guessed. Nothing is logged.
 */
internal class DefaultInstalledAppsRepository @Inject constructor(
    private val packages: PackageInventorySource,
    private val access: SpecialAccessSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : InstalledAppsRepository {
    override val ownPackageName: String get() = packages.ownPackageName

    override suspend fun installedApps(): List<InstalledApp> = inventory().apps

    override suspend fun inventory(): AppInventory = withContext(ioDispatcher) {
        val listed = packages.packages()
        val (core, visible) = listed.partition { it.uid < FIRST_APPLICATION_UID }
        // Every listed package, core components included: an installer can itself be one (adb's shell, UID 2000).
        val preinstalled = listed.associate { it.packageName to AppSecurityMappers.isPreinstalled(it.flags) }
        val raw = visible.mapNotNull { listedPackage ->
            ensureActive()
            packages.appPackage(listedPackage.packageName)
        }
        // App-ops only for the apps that request the permission (see [opState]).
        val opReads = APP_OPS.associateWith { op ->
            raw.filter { op.permission in it.requestedPermissions }.associate { app ->
                ensureActive()
                app.packageName to access.opMode(op.op, app.uid, app.packageName)
            }
        }
        val accessibility = access.enabledAccessibilityServices().map(AppSecurityMappers::packagesInComponentList)
        val listeners = access.enabledNotificationListeners().map(AppSecurityMappers::packagesInComponentList)
        val admins = access.activeAdminPackages()
        val vpn = access.vpnServicePackages()
        val listFailed = listOf(accessibility, listeners, admins, vpn).any { it.isFailure }
        val incomplete = mutableSetOf<String>()
        val apps = raw.map { app ->
            ensureActive()
            val battery = access.batteryExempt(app.packageName)
            // V0.7 step 11e: no signing certificates = an unknown signer; such an app is not fully read either.
            val readFailed = battery.isFailure || opReadFailed(app, opReads)
            if (listFailed || app.signingCertificates.isEmpty() || readFailed) incomplete += app.packageName
            val special = mapOf(
                SpecialAccess.ACCESSIBILITY to AppSecurityMappers.membership(accessibility, app.packageName),
                SpecialAccess.NOTIFICATION_ACCESS to AppSecurityMappers.membership(listeners, app.packageName),
                SpecialAccess.DEVICE_ADMIN to AppSecurityMappers.membership(admins, app.packageName),
                SpecialAccess.VPN_SERVICE to AppSecurityMappers.membership(vpn, app.packageName),
                SpecialAccess.UNRESTRICTED_BATTERY to AppSecurityMappers.booleanAccess(battery),
            ) + APP_OPS.associate { op -> op.access to opState(app, op, opReads.getValue(op)) }
            val installer = AppSecurityMappers.installerInfo(packages.installSource(app.packageName), preinstalled)
            app.toInstalledApp(special, installer)
        }
        // V0.7 step 11c: a listed app without package information at this moment (for example during its update) is
        // still installed; it is counted as not fully read, like an app whose access read failed.
        val read = raw.map { it.packageName }.toSet()
        incomplete += visible.map { it.packageName }.filter { it !in read }
        AppInventory(
            apps = apps,
            coreComponentsLeftOut = core.size,
            listedPackages = listed.map { it.packageName }.toSet(),
            incompletePackages = incomplete,
        )
    }

    /**
     * Whether one of [app]'s own app-op reads failed in this scan (V0.7 step 11c). An op that Android refused for
     * every app is "Not available on this device" (see [opState]), a limit of the phone, not a gap of this scan.
     */
    private fun opReadFailed(app: RawAppPackage, reads: Map<AppOp, Map<String, Result<Int>>>): Boolean =
        reads.values.any { byApp ->
            byApp[app.packageName]?.isFailure == true && !byApp.values.all { it.isFailure }
        }

    /**
     * One app-op's state for [app] (V0.5 step 13b, RISK-050). The op is read only for apps that **request** its
     * permission; [reads] holds those reads, by package. For an app that does not request it:
     * - **OFF**, without a read. A read would give OFF for every mode except an explicit "allow" or "foreground":
     *   the permission cannot be granted to an app that does not request it, and Android's default mode for these
     *   three ops is "default", which is OFF without the permission. Android's Settings list only apps that request
     *   the permission, so the user cannot allow it there for any other app. The one case that differs from a read
     *   is an "allow" set outside Settings (for example with `adb shell appops set`) on an app that does not request
     *   the permission; the phone check compares the scan with every "allow" `cmd appops` lists (`only_truth`).
     * - **NOT_AVAILABLE** when Android refused every read of this op in this scan, as a read for this app would have
     *   been refused too; so a capability that cannot be read is still shown as "Not available on this device".
     * Install unknown apps keeps its rule: "default" is OFF (`defaultFollowsPermission` false, OD-054).
     */
    private fun opState(app: RawAppPackage, op: AppOp, reads: Map<String, Result<Int>>): AccessState {
        val read = reads[app.packageName]
        return when {
            read != null -> AppSecurityMappers.opAccess(
                read,
                permissionGranted = op.defaultFollowsPermission && op.permission in app.grantedPermissions,
                defaultFollowsPermission = op.defaultFollowsPermission,
            )

            reads.isNotEmpty() && reads.values.all { it.isFailure } -> AccessState.NOT_AVAILABLE

            else -> AccessState.OFF
        }
    }

    /** One app-op: the access it gives, Android's op name, the permission it belongs to, and the "default" rule. */
    private class AppOp(
        val access: SpecialAccess,
        val op: String,
        val permission: String,
        val defaultFollowsPermission: Boolean,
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
            sharedUid = sharedUid,
        )

    internal companion object {
        /** `AppOpsManager.OPSTR_GET_USAGE_STATS`, `OPSTR_SYSTEM_ALERT_WINDOW` (public, API 21 and 23). */
        const val OP_GET_USAGE_STATS = "android:get_usage_stats"
        const val OP_SYSTEM_ALERT_WINDOW = "android:system_alert_window"

        /** No public `OPSTR_` constant (V0.5 Plan [A1]); the internal name is accepted (probe P12, 0 errors). */
        const val OP_REQUEST_INSTALL_PACKAGES = "android:request_install_packages"

        const val PERMISSION_USAGE_STATS = "android.permission.PACKAGE_USAGE_STATS"
        const val PERMISSION_SYSTEM_ALERT_WINDOW = "android.permission.SYSTEM_ALERT_WINDOW"
        const val PERMISSION_REQUEST_INSTALL_PACKAGES = "android.permission.REQUEST_INSTALL_PACKAGES"

        /** The three app-ops, in the order of [SpecialAccess]. */
        private val APP_OPS = listOf(
            AppOp(SpecialAccess.USAGE_ACCESS, OP_GET_USAGE_STATS, PERMISSION_USAGE_STATS, true),
            AppOp(SpecialAccess.OVERLAY, OP_SYSTEM_ALERT_WINDOW, PERMISSION_SYSTEM_ALERT_WINDOW, true),
            AppOp(
                SpecialAccess.INSTALL_UNKNOWN_APPS,
                OP_REQUEST_INSTALL_PACKAGES,
                PERMISSION_REQUEST_INSTALL_PACKAGES,
                false,
            ),
        )
    }
}
