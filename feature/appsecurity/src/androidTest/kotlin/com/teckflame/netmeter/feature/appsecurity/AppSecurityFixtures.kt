package com.teckflame.netmeter.feature.appsecurity

import com.teckflame.netmeter.core.domain.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import java.time.Instant
import java.time.LocalDate

/** Fixed app-security data for the screen tests (`:core:testing` is for JVM tests only). */
internal object AppSecurityFixtures {
    val scanTime: Instant = Instant.parse("2026-10-09T12:00:00Z")
    private const val SIGNER = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
    val fromPlay = InstallerInfo("com.android.vending", "com.android.vending", PackageSource.UNSPECIFIED, true)
    val fromFile = InstallerInfo(
        "com.google.android.packageinstaller",
        "com.google.android.packageinstaller",
        PackageSource.LOCAL_FILE,
        true,
    )

    fun access(vararg on: SpecialAccess): Map<SpecialAccess, AccessState> =
        SpecialAccess.entries.associateWith { if (it in on) AccessState.ON else AccessState.OFF }

    @Suppress("LongParameterList") // One parameter per field a test may change; all have defaults.
    fun app(
        packageName: String,
        installer: InstallerInfo = fromPlay,
        specialAccess: Map<SpecialAccess, AccessState> = access(),
        debuggable: Boolean = false,
        targetSdk: Int = 35,
        monitoringTool: String? = null,
        preinstalled: Boolean = false,
        granted: Set<String> = emptySet(),
    ) = InstalledApp(
        packageName = packageName,
        uid = 10_200,
        preinstalled = preinstalled,
        installer = installer,
        signerDigests = listOf(SIGNER),
        targetSdk = targetSdk,
        debuggable = debuggable,
        grantedPermissions = granted,
        specialAccess = specialAccess,
        monitoringTool = monitoringTool,
        firstInstalled = Instant.parse("2026-01-15T09:30:00Z"),
        lastUpdated = Instant.parse("2026-09-01T09:30:00Z"),
    )

    fun scanned(app: InstalledApp): ScannedApp {
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, AppSecurityRules.evaluate(app, source, scanTime))
    }

    /** R-01: sideloaded, accessibility and notification access ("Review recommended"). */
    val reader = scanned(
        app(
            packageName = "com.example.reader",
            installer = fromFile,
            specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS) +
                (SpecialAccess.OVERLAY to AccessState.DEFAULT_WITH_PERMISSION),
            granted = setOf("android.permission.CAMERA"),
        ),
    )

    /** R-08: a debuggable app from Google Play ("For your information"), pre-installed flag off. */
    val debug = scanned(app(packageName = "com.example.debug", debuggable = true))

    /** No findings, pre-installed. */
    val plain = scanned(app(packageName = "com.example.plain", preinstalled = true))

    /** One app per rule R-01..R-09 (and each R-01 variant), for "every finding has an action". */
    val onePerRule: List<ScannedApp> = listOf(
        reader,
        scanned(app("r01b", fromFile, access(SpecialAccess.ACCESSIBILITY, SpecialAccess.DEVICE_ADMIN))),
        scanned(app("r02", fromFile, access(SpecialAccess.ACCESSIBILITY))),
        scanned(app("r03", fromPlay, access(SpecialAccess.ACCESSIBILITY))),
        scanned(app("r04", fromPlay, access(SpecialAccess.NOTIFICATION_ACCESS))),
        scanned(app("r05", fromPlay, access(SpecialAccess.DEVICE_ADMIN))),
        scanned(app("r06", targetSdk = 22)),
        scanned(app("r07", fromPlay, access(SpecialAccess.INSTALL_UNKNOWN_APPS))),
        debug,
        scanned(app("r09", monitoringTool = "child_monitoring")),
    )

    fun scan(vararg apps: ScannedApp, markedOn: Map<String, LocalDate> = emptyMap()) =
        AppScan(scanTime, apps.toList(), coreComponentsLeftOut = 3, markedOn = markedOn)

    fun ScannedApp.marked(status: FindingStatus): ScannedApp = copy(findings = findings.map { it.withStatus(status) })

    /** Every app is named "Name of <package>"; installers too. */
    val names = DisplayLookups(
        label = { "Name of $it" },
        icon = { _, _ -> null },
        version = { "2.4.1" },
    )
}
