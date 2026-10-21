package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.source.appsecurity.ListedPackage
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.RawAppPackage
import com.teckflame.netmeter.core.data.source.appsecurity.RawInstallSource
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * TC-V05-008 and TC-V05-016 (JVM part; FR-APPSEC-001, -002, OD-042, OD-047, NFR-BATTERY-001): the repository reads
 * on demand only, maps every field, turns an unreadable access into NOT_AVAILABLE, skips a package removed during the
 * scan, and stops when cancelled. Fake sources stand in for the Android APIs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultInstalledAppsRepositoryTest {
    private val packages = FakePackageInventory()
    private val access = FakeSpecialAccess()

    private fun repository(dispatcher: CoroutineDispatcher) =
        DefaultInstalledAppsRepository(packages, access, dispatcher)

    @Test
    fun nothingIsReadUntilAScanIsRequested() = runTest {
        repository(StandardTestDispatcher(testScheduler)).ownPackageName

        assertEquals(0, packages.listReads)
        assertEquals(0, access.reads)
    }

    @Test
    fun everyFieldIsMapped() = runTest {
        val apps = repository(StandardTestDispatcher(testScheduler)).installedApps()
        val app = apps.single { it.packageName == SIDELOADED }

        assertEquals(10_123, app.uid)
        assertEquals(false, app.preinstalled)
        assertEquals(true, app.debuggable)
        assertEquals(28, app.targetSdk)
        assertEquals(setOf("android.permission.CAMERA"), app.grantedPermissions)
        assertEquals("other", app.monitoringTool)
        assertEquals(listOf("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), app.signerDigests)
        assertEquals(Instant.ofEpochMilli(1_000), app.firstInstalled)
        assertNull("0 means unknown", app.lastUpdated)
        assertEquals("com.google.android.packageinstaller", app.installer.installingPackage)
        assertEquals(true, app.installer.installerPreinstalled)
        assertEquals(AccessState.ON, app.access(SpecialAccess.ACCESSIBILITY))
        assertEquals(AccessState.ON, app.access(SpecialAccess.NOTIFICATION_ACCESS))
        assertEquals(AccessState.OFF, app.access(SpecialAccess.DEVICE_ADMIN))
        assertEquals(AccessState.ON, app.access(SpecialAccess.VPN_SERVICE))
        assertEquals(AccessState.OFF, app.access(SpecialAccess.USAGE_ACCESS))
        assertEquals(AccessState.ON, app.access(SpecialAccess.OVERLAY))
        assertEquals(AccessState.ON, app.access(SpecialAccess.INSTALL_UNKNOWN_APPS))
        assertEquals(AccessState.ON, app.access(SpecialAccess.UNRESTRICTED_BATTERY))
        assertEquals("V0.7: shared user ID", true, app.sharedUid)
        assertEquals(false, apps.single { it.packageName == INSTALLER }.sharedUid)
    }

    @Test
    fun unreadableAccessIsNotAvailableNeverGuessed() = runTest {
        access.failSettings = true
        access.failAppOps = true

        val apps = repository(StandardTestDispatcher(testScheduler)).installedApps()
        val app = apps.single { it.packageName == SIDELOADED }

        assertEquals(AccessState.NOT_AVAILABLE, app.access(SpecialAccess.ACCESSIBILITY))
        assertEquals(AccessState.NOT_AVAILABLE, app.access(SpecialAccess.NOTIFICATION_ACCESS))
        assertEquals(AccessState.NOT_AVAILABLE, app.access(SpecialAccess.USAGE_ACCESS))
        assertEquals(AccessState.NOT_AVAILABLE, app.access(SpecialAccess.OVERLAY))
        assertEquals(AccessState.NOT_AVAILABLE, app.access(SpecialAccess.INSTALL_UNKNOWN_APPS))
        assertEquals(AccessState.OFF, app.access(SpecialAccess.DEVICE_ADMIN))
    }

    @Test
    fun packageRemovedDuringTheScanIsSkipped() = runTest {
        packages.removed += SIDELOADED

        val names = repository(StandardTestDispatcher(testScheduler)).installedApps().map { it.packageName }

        assertEquals("core components are counted, not returned (step 13b)", listOf(INSTALLER, OWN), names)
    }

    /**
     * V0.7 step 11c: the inventory reports every listed package (what decides "still installed") and the apps it
     * couldn't read fully: a listed app without package information is still listed and counted.
     */
    @Test
    fun aListedAppWithoutPackageInformationIsListedAndIncomplete() = runTest {
        packages.removed += SIDELOADED

        val inventory = repository(StandardTestDispatcher(testScheduler)).inventory()

        assertEquals(setOf(SIDELOADED, INSTALLER, OWN, CORE), inventory.listedPackages)
        assertEquals(setOf(SIDELOADED), inventory.incompletePackages)
    }

    @Test
    fun aFullyReadInventoryIsComplete() = runTest {
        val inventory = repository(StandardTestDispatcher(testScheduler)).inventory()

        assertEquals(setOf(SIDELOADED, INSTALLER, OWN, CORE), inventory.listedPackages)
        assertTrue(inventory.incompletePackages.isEmpty())
    }

    /** A failed access list leaves every read app incomplete; one app's failed read only that app. */
    @Test
    fun failedAccessReadsMakeTheirAppsIncomplete() = runTest {
        access.failBattery = setOf(OWN)
        assertEquals(setOf(OWN), repository(StandardTestDispatcher(testScheduler)).inventory().incompletePackages)

        access.failSettings = true
        assertEquals(
            setOf(SIDELOADED, INSTALLER, OWN),
            repository(StandardTestDispatcher(testScheduler)).inventory().incompletePackages,
        )
    }

    /** Step 11e: an app without signing certificates (unknown signer) is not fully read. */
    @Test
    fun anAppWithoutSigningCertificatesIsIncomplete() = runTest {
        packages.noSigner += SIDELOADED

        val inventory = repository(StandardTestDispatcher(testScheduler)).inventory()

        assertEquals(setOf(SIDELOADED), inventory.incompletePackages)
        assertTrue(inventory.apps.single { it.packageName == SIDELOADED }.signerDigests.isEmpty())
    }

    /** An app-op Android refuses for every app is a limit of the phone ("Not available"), not a gap of this scan. */
    @Test
    fun anAppOpRefusedForEveryAppIsNotAGap() = runTest {
        access.failAppOps = true

        assertTrue(repository(StandardTestDispatcher(testScheduler)).inventory().incompletePackages.isEmpty())
    }

    @Test
    fun coreAndOwnPackageAreReturnedForTheUseCaseToLeaveOut() = runTest {
        val repository = repository(StandardTestDispatcher(testScheduler))
        val scan = ScanAppsUseCase(
            repository,
            FakeFindingMarkRepository(),
            FakeClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()

        val result = (scan as DomainResult.Success).value
        assertEquals(1, result.coreComponentsLeftOut)
        assertEquals(listOf(SIDELOADED, INSTALLER, OWN), result.apps.map { it.app.packageName })
        assertTrue(result.apps.single { it.app.packageName == OWN }.findings.isEmpty())
        val sideloaded = result.apps.single { it.app.packageName == SIDELOADED }
        assertEquals(InstallSourceCategory.SIDELOADED, sideloaded.installSource.category)
        assertEquals(Classification.SUSPICIOUS, sideloaded.highestActive)
    }

    @Test
    fun scanStopsWhenCancelled() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        packages.onRead = { packages.cancel?.invoke() }
        val job = async(dispatcher) { repository(dispatcher).installedApps() }
        packages.cancel = { job.cancel() }

        val outcome = runCatching { job.await() }

        assertTrue(outcome.exceptionOrNull() is CancellationException)
        assertTrue("stopped before reading every package", packages.appReads < packages.names.size)
    }

    private class FakePackageInventory : PackageInventorySource {
        val names = listOf(SIDELOADED, INSTALLER, OWN, CORE)
        val removed = mutableSetOf<String>()
        val noSigner = mutableSetOf<String>()
        var listReads = 0
        var appReads = 0
        var onRead: () -> Unit = {}
        var cancel: (() -> Unit)? = null

        override val ownPackageName = OWN

        override fun packages(): List<ListedPackage> {
            listReads++
            return names.map { name ->
                when (name) {
                    SIDELOADED -> ListedPackage(name, 10_123, AppSecurityMappers.FLAG_DEBUGGABLE)
                    CORE -> ListedPackage(name, 1_000, AppSecurityMappers.FLAG_SYSTEM)
                    INSTALLER -> ListedPackage(name, 10_050, AppSecurityMappers.FLAG_SYSTEM)
                    else -> ListedPackage(name, 10_300, 0)
                }
            }
        }

        override fun appPackage(packageName: String): RawAppPackage? {
            appReads++
            onRead()
            if (packageName in removed) return null
            return rawPackage(packageName).let {
                if (packageName in noSigner) it.copy(signingCertificates = emptyList()) else it
            }
        }

        private fun rawPackage(packageName: String): RawAppPackage = when (packageName) {
            SIDELOADED -> RawAppPackage(
                packageName = SIDELOADED,
                uid = 10_123,
                flags = AppSecurityMappers.FLAG_DEBUGGABLE,
                targetSdk = 28,
                grantedPermissions = setOf("android.permission.CAMERA"),
                signingCertificates = listOf("abc".toByteArray()),
                firstInstallTime = 1_000,
                lastUpdateTime = 0,
                monitoringTool = "other",
                requestedPermissions = setOf(
                    "android.permission.CAMERA",
                    "android.permission.PACKAGE_USAGE_STATS",
                    "android.permission.SYSTEM_ALERT_WINDOW",
                    "android.permission.REQUEST_INSTALL_PACKAGES",
                ),
                sharedUid = true,
            )

            CORE -> raw(CORE, uid = 1_000, flags = AppSecurityMappers.FLAG_SYSTEM)

            INSTALLER -> raw(INSTALLER, uid = 10_050, flags = AppSecurityMappers.FLAG_SYSTEM)

            else -> raw(packageName, uid = 10_300, flags = 0)
        }

        override fun installSource(packageName: String): RawInstallSource? = when (packageName) {
            SIDELOADED -> RawInstallSource(36, INSTALLER, INSTALLER, 3)
            else -> RawInstallSource(36, null, null, 0)
        }

        private fun raw(name: String, uid: Int, flags: Int) =
            RawAppPackage(name, uid, flags, 36, emptySet(), listOf(name.toByteArray()), 1, 1, null)
    }

    private class FakeSpecialAccess : SpecialAccessSource {
        var failSettings = false
        var failAppOps = false
        var failBattery: Set<String> = emptySet()
        var reads = 0

        private fun <T> read(fail: Boolean, value: T): Result<T> {
            reads++
            return if (fail) Result.failure(SecurityException("refused")) else Result.success(value)
        }

        override fun enabledAccessibilityServices() = read(failSettings, "$SIDELOADED/.Service")

        override fun enabledNotificationListeners() = read(failSettings, "$SIDELOADED/.Listener:other/.L")

        override fun activeAdminPackages() = read(false, setOf("com.example.work"))

        override fun vpnServicePackages() = read(false, setOf(SIDELOADED))

        override fun opMode(op: String, uid: Int, packageName: String): Result<Int> = read(
            failAppOps,
            when {
                packageName != SIDELOADED -> AppSecurityMappers.MODE_DEFAULT
                op == DefaultInstalledAppsRepository.OP_GET_USAGE_STATS -> AppSecurityMappers.MODE_DEFAULT
                else -> AppSecurityMappers.MODE_ALLOWED
            },
        )

        override fun batteryExempt(packageName: String) = read(packageName in failBattery, packageName == SIDELOADED)
    }

    private companion object {
        const val SIDELOADED = "com.example.sideloaded"
        const val INSTALLER = "com.google.android.packageinstaller"
        const val OWN = "com.teckflame.netlucid"
        const val CORE = "android"
    }
}
