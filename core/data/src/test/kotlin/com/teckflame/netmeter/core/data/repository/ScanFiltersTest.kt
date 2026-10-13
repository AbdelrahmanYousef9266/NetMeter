package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.source.appsecurity.ListedPackage
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.RawAppPackage
import com.teckflame.netmeter.core.data.source.appsecurity.RawInstallSource
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.FIRST_APPLICATION_UID
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * V0.5 step 13b (RISK-050, TC-V05-018): the two scan filters change nothing for the apps a scan shows.
 * 1. Android's core components (UID below 10 000) are left out before their per-package reads and only counted.
 * 2. App-ops are read only for apps that request the matching permission; the others are OFF without a read, which
 *    is what a read gives for them under every mode except an explicit "allow"/"foreground" set outside Settings.
 * The reference is the step 8-13 algorithm, kept here as [readAllAsBefore]: read every package and every app-op.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanFiltersTest {
    private val inventory = FixtureInventory()
    private val access = FixtureAccess()
    private val repository = DefaultInstalledAppsRepository(inventory, access, UnconfinedTestDispatcher())

    @Test
    fun appsAtOrAbove10000AreTheSameAsBeforeAndCoreComponentsOnlyCounted() = runTest {
        val before = readAllAsBefore()

        val now = repository.inventory()

        assertEquals("apps at or above UID 10 000", before.filter { it.uid >= FIRST_APPLICATION_UID }, now.apps)
        assertEquals(before.count { it.uid < FIRST_APPLICATION_UID }, now.coreComponentsLeftOut)
        assertEquals(3, now.coreComponentsLeftOut)
    }

    @Test
    fun theScanResultIsTheSameAsBefore() = runTest {
        val beforeRepository = object : InstalledAppsRepository {
            override val ownPackageName = OWN

            override suspend fun installedApps(): List<InstalledApp> = readAllAsBefore()
        }
        val clock = FakeClock()

        val before = ScanAppsUseCase(
            beforeRepository,
            FakeFindingMarkRepository(),
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()
        val now = ScanAppsUseCase(
            repository,
            FakeFindingMarkRepository(),
            clock,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()

        assertEquals((before as DomainResult.Success).value, (now as DomainResult.Success).value)
    }

    @Test
    fun coreComponentsGetNoPerPackageRead() = runTest {
        repository.inventory()

        val core = inventory.listed.filter { it.uid < FIRST_APPLICATION_UID }.map { it.packageName }.toSet()
        assertTrue("no getPackageInfo for core components", inventory.appReads.none { it in core })
        assertTrue("no install-source read for core components", inventory.sourceReads.none { it in core })
        assertTrue("no app-op or battery read for core components", access.packageReads.none { it in core })
    }

    @Test
    fun anInstallerThatIsACoreComponentKeepsItsPreInstalledFlag() = runTest {
        val adbInstalled = repository.inventory().apps.single { it.packageName == ADB_INSTALLED }

        assertEquals(SHELL, adbInstalled.installer.installingPackage)
        assertEquals("the shell (UID 2000) is pre-installed", true, adbInstalled.installer.installerPreinstalled)
    }

    @Test
    fun appOpsAreReadOnlyForAppsThatRequestThePermission() = runTest {
        val apps = repository.inventory().apps.associateBy { it.packageName }

        val read = access.opReads.map { it.second }.toSet()
        assertEquals(setOf(OVERLAY_REQUESTER, USAGE_REQUESTER, INSTALLER_APP), read)
        assertEquals(AccessState.ON, apps.getValue(OVERLAY_REQUESTER).access(SpecialAccess.OVERLAY))
        assertEquals(
            AccessState.DEFAULT_WITH_PERMISSION,
            apps.getValue(USAGE_REQUESTER).access(SpecialAccess.USAGE_ACCESS),
        )
        assertEquals(AccessState.ON, apps.getValue(INSTALLER_APP).access(SpecialAccess.INSTALL_UNKNOWN_APPS))
        NON_REQUESTING.forEach { name ->
            listOf(SpecialAccess.USAGE_ACCESS, SpecialAccess.OVERLAY, SpecialAccess.INSTALL_UNKNOWN_APPS).forEach {
                assertEquals("$name $it", AccessState.OFF, apps.getValue(name).access(it))
            }
        }
    }

    /**
     * What the previous code gave a non-requesting app, mode by mode: OFF for "default", "ignored", and "errored"
     * (its permission cannot be granted), so skipping the read changes nothing there. Only an explicit "allow" or
     * "foreground" would have been ON; Settings cannot set that for an app that does not request the permission.
     */
    @Test
    fun nonRequestingAppsGetWhatAReadGaveForEveryModeSettingsCanProduce() {
        val modes =
            listOf(AppSecurityMappers.MODE_DEFAULT, AppSecurityMappers.MODE_IGNORED, AppSecurityMappers.MODE_ERRORED)
        modes.forEach { mode ->
            listOf(true, false).forEach { follows ->
                assertEquals(
                    "mode $mode, default follows permission $follows",
                    AccessState.OFF,
                    AppSecurityMappers.opAccess(Result.success(mode), permissionGranted = false, follows),
                )
            }
        }
        // The boundary, stated: an "allow" set outside Settings would have read as ON.
        val allowed = Result.success(AppSecurityMappers.MODE_ALLOWED)
        assertEquals(AccessState.ON, AppSecurityMappers.opAccess(allowed, permissionGranted = false, true))
    }

    @Test
    fun anOpAndroidRefusesForEveryRequesterStaysNotAvailableForEveryApp() = runTest {
        access.refuseAppOps = true

        val apps = repository.inventory().apps

        assertTrue(apps.all { it.access(SpecialAccess.OVERLAY) == AccessState.NOT_AVAILABLE })
        assertTrue(apps.all { it.access(SpecialAccess.USAGE_ACCESS) == AccessState.NOT_AVAILABLE })
        assertTrue(apps.all { it.access(SpecialAccess.INSTALL_UNKNOWN_APPS) == AccessState.NOT_AVAILABLE })
        val before = readAllAsBefore().filter { it.uid >= FIRST_APPLICATION_UID }
        assertEquals("as before: every read refused", before, apps)
    }

    /** The step 8-13 algorithm: every listed package read, every app-op read, the same mappers. */
    private fun readAllAsBefore(): List<InstalledApp> {
        val raw = inventory.listed.mapNotNull { inventory.appPackage(it.packageName) }
        val preinstalled = raw.associate { it.packageName to AppSecurityMappers.isPreinstalled(it.flags) }
        val accessibility = access.enabledAccessibilityServices().map(AppSecurityMappers::packagesInComponentList)
        val listeners = access.enabledNotificationListeners().map(AppSecurityMappers::packagesInComponentList)
        val admins = access.activeAdminPackages()
        val vpn = access.vpnServicePackages()
        return raw.map { app ->
            fun op(name: String, permission: String?, follows: Boolean) = AppSecurityMappers.opAccess(
                access.opMode(name, app.uid, app.packageName),
                permissionGranted = permission != null && permission in app.grantedPermissions,
                defaultFollowsPermission = follows,
            )
            val special = mapOf(
                SpecialAccess.ACCESSIBILITY to AppSecurityMappers.membership(accessibility, app.packageName),
                SpecialAccess.NOTIFICATION_ACCESS to AppSecurityMappers.membership(listeners, app.packageName),
                SpecialAccess.DEVICE_ADMIN to AppSecurityMappers.membership(admins, app.packageName),
                SpecialAccess.VPN_SERVICE to AppSecurityMappers.membership(vpn, app.packageName),
                SpecialAccess.USAGE_ACCESS to op(OP_USAGE, PERMISSION_USAGE, true),
                SpecialAccess.OVERLAY to op(OP_OVERLAY, PERMISSION_OVERLAY, true),
                SpecialAccess.INSTALL_UNKNOWN_APPS to op(OP_INSTALL, null, false),
                SpecialAccess.UNRESTRICTED_BATTERY to battery(app.packageName),
            )
            InstalledApp(
                packageName = app.packageName,
                uid = app.uid,
                preinstalled = AppSecurityMappers.isPreinstalled(app.flags),
                installer = AppSecurityMappers.installerInfo(inventory.installSource(app.packageName), preinstalled),
                signerDigests = AppSecurityMappers.signerDigests(app.signingCertificates),
                targetSdk = app.targetSdk,
                debuggable = AppSecurityMappers.isDebuggable(app.flags),
                grantedPermissions = app.grantedPermissions,
                specialAccess = special,
                monitoringTool = app.monitoringTool,
                firstInstalled = app.firstInstallTime.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
                lastUpdated = app.lastUpdateTime.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            )
        }
    }

    private fun battery(packageName: String) = AppSecurityMappers.booleanAccess(access.batteryExempt(packageName))

    /** One fixture package: its list entry, permissions, and the op modes Android reports for it. */
    private class Fixture(
        val name: String,
        val uid: Int,
        val flags: Int = 0,
        val requested: Set<String> = emptySet(),
        val granted: Set<String> = emptySet(),
        val modes: Map<String, Int> = emptyMap(),
        val installer: String? = PLAY,
    )

    private class FixtureInventory : PackageInventorySource {
        val fixtures = listOf(
            // Core components (UID below 10 000), one of them an installer (adb's shell).
            Fixture("android", 1_000, AppSecurityMappers.FLAG_SYSTEM, modes = ALL_ALLOWED, installer = null),
            Fixture(SHELL, 2_000, AppSecurityMappers.FLAG_SYSTEM, modes = ALL_ALLOWED, installer = null),
            Fixture("com.android.phone", 1_001, AppSecurityMappers.FLAG_SYSTEM, installer = null),
            // Requesting apps.
            Fixture(
                OVERLAY_REQUESTER,
                10_101,
                requested = setOf(PERMISSION_OVERLAY),
                modes = mapOf(OP_OVERLAY to ALLOWED),
            ),
            Fixture(
                USAGE_REQUESTER,
                10_102,
                AppSecurityMappers.FLAG_SYSTEM,
                requested = setOf(PERMISSION_USAGE),
                granted = setOf(PERMISSION_USAGE),
                modes = mapOf(OP_USAGE to AppSecurityMappers.MODE_DEFAULT),
            ),
            Fixture(
                INSTALLER_APP,
                10_103,
                requested = setOf(PERMISSION_INSTALL),
                modes = mapOf(OP_INSTALL to ALLOWED),
            ),
            // Non-requesting apps, under every mode Settings can produce for them.
            Fixture(NON_REQUESTING[0], 10_201, modes = mapOf(OP_OVERLAY to AppSecurityMappers.MODE_DEFAULT)),
            Fixture(
                NON_REQUESTING[1],
                10_202,
                AppSecurityMappers.FLAG_SYSTEM,
                modes = mapOf(OP_USAGE to AppSecurityMappers.MODE_IGNORED),
            ),
            Fixture(NON_REQUESTING[2], 10_203, modes = mapOf(OP_INSTALL to AppSecurityMappers.MODE_ERRORED)),
            // Installed by adb: its installer is a core component.
            Fixture(ADB_INSTALLED, 10_301, installer = SHELL),
            Fixture(OWN, 10_400, installer = null),
        )
        val listed = fixtures.map { ListedPackage(it.name, it.uid, it.flags) }
        val appReads = mutableListOf<String>()
        val sourceReads = mutableListOf<String>()

        override val ownPackageName = OWN

        override fun packages(): List<ListedPackage> = listed

        override fun appPackage(packageName: String): RawAppPackage? {
            appReads += packageName
            val f = fixtures.first { it.name == packageName }
            return RawAppPackage(
                packageName = f.name,
                uid = f.uid,
                flags = f.flags,
                targetSdk = 35,
                grantedPermissions = f.granted,
                signingCertificates = listOf(f.name.toByteArray()),
                firstInstallTime = 1_000,
                lastUpdateTime = 2_000,
                monitoringTool = null,
                requestedPermissions = f.requested + f.granted,
            )
        }

        override fun installSource(packageName: String): RawInstallSource {
            sourceReads += packageName
            val installer = fixtures.first { it.name == packageName }.installer
            return RawInstallSource(36, installer, installer, 0)
        }

        fun modes(packageName: String) = fixtures.first { it.name == packageName }.modes
    }

    private inner class FixtureAccess : SpecialAccessSource {
        var refuseAppOps = false
        val opReads = mutableListOf<Pair<String, String>>()
        val packageReads = mutableListOf<String>()

        override fun enabledAccessibilityServices() = Result.success<String?>("$ADB_INSTALLED/.Service")

        override fun enabledNotificationListeners() = Result.success<String?>(null)

        override fun activeAdminPackages() = Result.success(setOf("android"))

        override fun vpnServicePackages() = Result.success(emptySet<String>())

        override fun opMode(op: String, uid: Int, packageName: String): Result<Int> {
            opReads += op to packageName
            packageReads += packageName
            if (refuseAppOps) return Result.failure(SecurityException("refused"))
            return Result.success(inventory.modes(packageName)[op] ?: AppSecurityMappers.MODE_DEFAULT)
        }

        override fun batteryExempt(packageName: String): Result<Boolean> {
            packageReads += packageName
            return Result.success(packageName == OVERLAY_REQUESTER)
        }
    }

    private companion object {
        const val OWN = "com.teckflame.netmeter"
        const val PLAY = "com.android.vending"
        const val SHELL = "com.android.shell"
        const val OVERLAY_REQUESTER = "com.example.overlay"
        const val USAGE_REQUESTER = "com.example.usage"
        const val INSTALLER_APP = "com.example.store"
        const val ADB_INSTALLED = "com.example.adb"
        val NON_REQUESTING = listOf("com.example.plain", "com.example.system", "com.example.other")
        const val OP_USAGE = DefaultInstalledAppsRepository.OP_GET_USAGE_STATS
        const val OP_OVERLAY = DefaultInstalledAppsRepository.OP_SYSTEM_ALERT_WINDOW
        const val OP_INSTALL = DefaultInstalledAppsRepository.OP_REQUEST_INSTALL_PACKAGES
        const val PERMISSION_USAGE = DefaultInstalledAppsRepository.PERMISSION_USAGE_STATS
        const val PERMISSION_OVERLAY = DefaultInstalledAppsRepository.PERMISSION_SYSTEM_ALERT_WINDOW
        const val PERMISSION_INSTALL = DefaultInstalledAppsRepository.PERMISSION_REQUEST_INSTALL_PACKAGES
        const val ALLOWED = AppSecurityMappers.MODE_ALLOWED
        val ALL_ALLOWED = mapOf(OP_USAGE to ALLOWED, OP_OVERLAY to ALLOWED, OP_INSTALL to ALLOWED)
    }
}
