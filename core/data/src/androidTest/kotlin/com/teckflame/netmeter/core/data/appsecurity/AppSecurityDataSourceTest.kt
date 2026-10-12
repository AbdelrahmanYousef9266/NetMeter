package com.teckflame.netmeter.core.data.appsecurity

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.appsecurity.FIRST_APPLICATION_UID
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V05-008 (FR-APPSEC-001, -002, OD-042; V0.5 Plan §2; probes P11-P15): the real Android data sources on the
 * device. Runs in CI on API 36 for every pull request and on API 29 and 33 in the weekly and manual runs, so each
 * API-level branch of the install source runs on a real system. Checks NetMeter's own (test) package and that every
 * read either succeeds or is reported as unreadable, never thrown. Logs nothing.
 */
@RunWith(AndroidJUnit4::class)
class AppSecurityDataSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inventory = AndroidPackageInventorySource(context)
    private val access = AndroidSpecialAccessSource(context)
    private val own = context.packageName

    @Test
    fun ownPackageIsVisibleWithItsFields() {
        assertTrue(own in inventory.packages().map { it.packageName })
        val raw = requireNotNull(inventory.appPackage(own))

        assertTrue(raw.uid >= FIRST_APPLICATION_UID)
        assertTrue(raw.targetSdk >= Build.VERSION_CODES.Q)
        assertTrue(raw.signingCertificates.isNotEmpty())
        AppSecurityMappers.signerDigests(raw.signingCertificates).forEach { assertTrue(it.matches(HEX_64)) }
    }

    @Test
    fun removedPackageGivesNull() {
        assertNull(inventory.appPackage("com.teckflame.netmeter.no.such.package"))
    }

    /** Each API level gives exactly its fields (V0.5 Plan §2 row 12). */
    @Test
    fun installSourceUsesTheBranchOfThisApiLevel() {
        val raw = requireNotNull(inventory.installSource(own))

        assertEquals(Build.VERSION.SDK_INT, raw.sdkInt)
        when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R -> {
                assertNull(raw.initiating)
                assertNull(raw.packageSource)
            }

            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> assertNull(raw.packageSource)

            else -> assertNotNull(raw.packageSource)
        }
    }

    /** Probe P12: every special-access read works for an app (no permission needed). */
    @Test
    fun specialAccessReadsSucceed() {
        val uid = requireNotNull(inventory.appPackage(own)).uid

        assertTrue(access.enabledAccessibilityServices().isSuccess)
        // Confirmed readable on Android 16 (P12). On older versions it is recorded, not required: an unreadable
        // setting is shown as "not available on this device" (NFR-COMPAT-004).
        val listeners = access.enabledNotificationListeners()
        println("API ${Build.VERSION.SDK_INT}: enabled_notification_listeners readable = ${listeners.isSuccess}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) assertTrue(listeners.isSuccess)
        assertTrue(access.activeAdminPackages().isSuccess)
        assertTrue(access.vpnServicePackages().isSuccess)
        assertTrue(access.opMode(DefaultInstalledAppsRepository.OP_GET_USAGE_STATS, uid, own).isSuccess)
        assertTrue(access.opMode(DefaultInstalledAppsRepository.OP_SYSTEM_ALERT_WINDOW, uid, own).isSuccess)
        assertTrue(access.opMode(DefaultInstalledAppsRepository.OP_REQUEST_INSTALL_PACKAGES, uid, own).isSuccess)
        assertTrue(access.batteryExempt(own).isSuccess)
    }

    @Test
    fun repositoryAndScanRunOnTheDevice() = runBlocking {
        val repository = DefaultInstalledAppsRepository(inventory, access, Dispatchers.IO)

        val apps = repository.installedApps()
        assertTrue(apps.any { it.packageName == own })
        assertTrue(apps.all { app -> app.signerDigests.all { it.matches(HEX_64) } })

        val scan = ScanAppsUseCase(
            repository,
            InMemoryFindingMarks(),
            AndroidClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()
        val result = (scan as DomainResult.Success).value
        assertTrue(result.apps.none { it.app.isCoreComponent })
        assertTrue(result.apps.single { it.app.packageName == own }.findings.isEmpty())
    }

    private companion object {
        val HEX_64 = Regex("[0-9a-f]{64}")
    }
}
