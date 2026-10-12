package com.teckflame.netmeter.core.testing.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import java.time.Instant

/** Deterministic app-security fixtures (V0.5). Every value is fixed; nothing comes from a real device. */
object AppSecurityTestData {
    val scanTime: Instant = Instant.parse("2026-10-09T12:00:00Z")
    val installed: Instant = Instant.parse("2026-01-15T09:30:00Z")

    const val SIGNER = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
    const val OTHER_SIGNER = "0f1e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0"
    const val NETMETER = "com.teckflame.netmeter"

    val fromPlay = InstallerInfo("com.android.vending", "com.android.vending", PackageSource.UNSPECIFIED, true)
    val fromFile = InstallerInfo(
        "com.google.android.packageinstaller",
        "com.google.android.packageinstaller",
        PackageSource.LOCAL_FILE,
        true,
    )
    val noInstaller = InstallerInfo(null, null, PackageSource.UNSPECIFIED, null)

    /** Every special access OFF unless listed in [on]. */
    fun access(vararg on: SpecialAccess): Map<SpecialAccess, AccessState> =
        SpecialAccess.entries.associateWith { if (it in on) AccessState.ON else AccessState.OFF }

    @Suppress("LongParameterList") // One parameter per field a test may change; all have defaults.
    fun app(
        packageName: String = "com.example.app",
        uid: Int = 10_200,
        preinstalled: Boolean = false,
        installer: InstallerInfo = fromPlay,
        signer: String = SIGNER,
        targetSdk: Int = 35,
        debuggable: Boolean = false,
        granted: Set<String> = emptySet(),
        specialAccess: Map<SpecialAccess, AccessState> = access(),
        monitoringTool: String? = null,
        sharedUid: Boolean = false,
    ) = InstalledApp(
        packageName = packageName,
        uid = uid,
        preinstalled = preinstalled,
        installer = installer,
        signerDigests = listOf(signer),
        targetSdk = targetSdk,
        debuggable = debuggable,
        grantedPermissions = granted,
        specialAccess = specialAccess,
        monitoringTool = monitoringTool,
        firstInstalled = installed,
        lastUpdated = installed,
        sharedUid = sharedUid,
    )
}
