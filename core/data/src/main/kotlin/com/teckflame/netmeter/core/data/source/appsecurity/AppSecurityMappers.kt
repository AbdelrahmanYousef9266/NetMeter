package com.teckflame.netmeter.core.data.source.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import java.security.MessageDigest

/*
 * Pure mappings from what the Android sources read to the domain's app-security model (V0.5 Plan §2, ADR-0015).
 * No Android type appears here, so every branch, including each API level of the install source, is tested on the
 * JVM (DefaultInstalledAppsRepositoryTest, AppSecurityMappersTest).
 */

/** What `PackageManager` gives for one package (V0.5 Plan §2 rows 1, 3, 13-20; probe P11, P14, P15). */
internal data class RawAppPackage(
    val packageName: String,
    val uid: Int,
    val flags: Int,
    val targetSdk: Int,
    val grantedPermissions: Set<String>,
    /** DER-encoded current signing certificates (`SigningInfo.apkContentsSigners`). */
    val signingCertificates: List<ByteArray>,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    /** `isMonitoringTool` from `<application>` meta-data; the `<manifest>` placement is not visible (probe P14). */
    val monitoringTool: String?,
    /** Every permission the app requests (granted or not); app-ops are read only for apps that request them. */
    val requestedPermissions: Set<String> = grantedPermissions,
    /** Whether `PackageInfo.sharedUserId` is set (V0.7 plan §3.3); the ID itself is never kept. */
    val sharedUid: Boolean = false,
)

/**
 * One package of the visible-package list (`getInstalledPackages(0)`, already read for the list): its UID and
 * `ApplicationInfo.flags`, so core components (UID below 10 000) can be left out before any per-package read, and
 * the pre-installed flag of every package (installers included) is known without one (V0.5 step 13b, RISK-050).
 */
internal data class ListedPackage(val packageName: String, val uid: Int, val flags: Int)

/**
 * The raw install-source reading of one package (V0.5 Plan §2 row 12; probe P13). [sdkInt] says which fields Android
 * provides: API 29 only the installer (`getInstallerPackageName`); API 30-32 also the initiating package
 * (`getInstallSourceInfo`); API 33+ also the package source.
 */
internal data class RawInstallSource(
    val sdkInt: Int,
    val installing: String?,
    val initiating: String?,
    val packageSource: Int?,
)

internal object AppSecurityMappers {
    /** `ApplicationInfo.FLAG_SYSTEM` and `FLAG_UPDATED_SYSTEM_APP` (stable framework values). */
    const val FLAG_SYSTEM = 1
    const val FLAG_UPDATED_SYSTEM_APP = 1 shl 7
    const val FLAG_DEBUGGABLE = 1 shl 1

    /** `AppOpsManager.MODE_*` (stable framework values). */
    const val MODE_ALLOWED = 0
    const val MODE_IGNORED = 1
    const val MODE_ERRORED = 2
    const val MODE_DEFAULT = 3
    const val MODE_FOREGROUND = 4

    private const val API_30 = 30
    private const val API_33 = 33

    /** `PackageInstaller.PACKAGE_SOURCE_*` values 0-4 (API 33), in [PackageSource] order. */
    private val PACKAGE_SOURCES = listOf(
        PackageSource.UNSPECIFIED,
        PackageSource.OTHER,
        PackageSource.STORE,
        PackageSource.LOCAL_FILE,
        PackageSource.DOWNLOADED_FILE,
    )

    fun isPreinstalled(flags: Int): Boolean = flags and (FLAG_SYSTEM or FLAG_UPDATED_SYSTEM_APP) != 0

    fun isDebuggable(flags: Int): Boolean = flags and FLAG_DEBUGGABLE != 0

    /**
     * Packages in a `Settings.Secure` component list (`pkg/cls:pkg/cls`), as used by
     * `enabled_accessibility_services` and `enabled_notification_listeners` (probe P12). Null or empty means none.
     */
    fun packagesInComponentList(setting: String?): Set<String> = setting.orEmpty().split(':')
        .map { it.substringBefore('/').trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    /** ON or OFF for [packageName] from a readable set; NOT_AVAILABLE when Android did not let NetMeter read it. */
    fun membership(packages: Result<Set<String>>, packageName: String): AccessState = packages.fold(
        onSuccess = { if (packageName in it) AccessState.ON else AccessState.OFF },
        onFailure = { AccessState.NOT_AVAILABLE },
    )

    /**
     * An app-op mode as an access state (probe P12: the check gives the **effective** mode). Allowed and foreground
     * are ON; ignored and errored are OFF. "Default" means Android decides by the permission when
     * [defaultFollowsPermission] (Usage Access, overlay): with [permissionGranted] it is DEFAULT_WITH_PERMISSION,
     * which counts as allowed (OD-054, decided 2026-10-10 after the check against Android's Settings); without the
     * permission it is OFF. Otherwise "default" is OFF (install unknown apps needs an explicit allow). An
     * unreadable mode is NOT_AVAILABLE.
     */
    fun opAccess(mode: Result<Int>, permissionGranted: Boolean, defaultFollowsPermission: Boolean): AccessState =
        mode.fold(
            onSuccess = {
                when (it) {
                    MODE_ALLOWED, MODE_FOREGROUND -> AccessState.ON

                    MODE_DEFAULT -> if (defaultFollowsPermission && permissionGranted) {
                        AccessState.DEFAULT_WITH_PERMISSION
                    } else {
                        AccessState.OFF
                    }

                    else -> AccessState.OFF
                }
            },
            onFailure = { AccessState.NOT_AVAILABLE },
        )

    fun booleanAccess(value: Result<Boolean>): AccessState = value.fold(
        onSuccess = { if (it) AccessState.ON else AccessState.OFF },
        onFailure = { AccessState.NOT_AVAILABLE },
    )

    /**
     * The classifier's inputs (OD-053): only the fields Android provides on [RawInstallSource.sdkInt] are used, so an
     * API 29 reading never claims an initiating package or a package source. [preinstalled] maps each visible
     * package to its pre-installed flag; an installer that is not visible gives null (never a guess).
     */
    fun installerInfo(raw: RawInstallSource?, preinstalled: Map<String, Boolean>): InstallerInfo {
        if (raw == null) return InstallerInfo(installingPackage = null)
        val installing = raw.installing?.takeIf { it.isNotBlank() }
        return InstallerInfo(
            installingPackage = installing,
            initiatingPackage = raw.initiating?.takeIf { raw.sdkInt >= API_30 && it.isNotBlank() },
            packageSource = raw.packageSource?.takeIf { raw.sdkInt >= API_33 }?.let { PACKAGE_SOURCES.getOrNull(it) },
            installerPreinstalled = installing?.let { preinstalled[it] },
        )
    }

    /** SHA-256 (lowercase hex) of each signing certificate (V0.5 Plan §2 row 13). */
    fun signerDigests(certificates: List<ByteArray>): List<String> = certificates.map { certificate ->
        MessageDigest.getInstance("SHA-256").digest(certificate).joinToString("") { "%02x".format(it) }
    }
}
