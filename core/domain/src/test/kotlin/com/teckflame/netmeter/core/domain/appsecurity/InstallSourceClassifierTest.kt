package com.teckflame.netmeter.core.domain.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.APP_STORE
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.PREINSTALLED_OR_OEM
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.RESTORED
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.SIDELOADED
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.UNKNOWN
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory.WEB_APP
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * TC-V05-007 (FR-APPSEC-001, -003, RISK-048, OD-053): install-source categories, one positive and one boundary case
 * each; ambiguous input is UNKNOWN, never SIDELOADED; RESTORED and UNKNOWN are never APP_STORE.
 */
class InstallSourceClassifierTest {
    private fun category(
        installing: String?,
        initiating: String? = installing,
        source: PackageSource? = PackageSource.UNSPECIFIED,
        installerPreinstalled: Boolean? = null,
        preinstalled: Boolean = false,
        packageName: String = "com.example.app",
    ): InstallSourceCategory = InstallSourceClassifier.classify(
        packageName,
        preinstalled,
        InstallerInfo(installing, initiating, source, installerPreinstalled),
    ).category

    @Test
    fun appStore() {
        assertEquals(APP_STORE, category("com.android.vending", installerPreinstalled = true))
        assertEquals(APP_STORE, category("com.sec.android.app.samsungapps"))
        // Boundary: the store list is exact; a look-alike name is not a store.
        assertNotEquals(APP_STORE, category("com.android.vending.fake", installerPreinstalled = false))
    }

    @Test
    fun preinstalledOrOem() {
        assertEquals(PREINSTALLED_OR_OEM, category("com.android.vending", preinstalled = true))
        assertEquals(PREINSTALLED_OR_OEM, category("com.carrier.installer", installerPreinstalled = true))
        // Boundary: a pre-installed app wins over every installer signal, even adb.
        assertEquals(PREINSTALLED_OR_OEM, category(null, "com.android.shell", preinstalled = true))
    }

    @Test
    fun restored() {
        assertEquals(RESTORED, category("com.sec.android.easyMover", installerPreinstalled = true))
        assertEquals(RESTORED, category("com.google.android.apps.restore"))
        // Boundary: an app restored by Smart Switch that was originally installed from a file is RESTORED.
        assertEquals(RESTORED, category("com.sec.android.easyMover", source = PackageSource.LOCAL_FILE))
    }

    @Test
    fun webApp() {
        assertEquals(WEB_APP, category("com.android.chrome", installerPreinstalled = true))
        assertEquals(WEB_APP, category(null, packageName = "org.chromium.webapk.a1b2c3"))
        // Boundary: the prefix must match exactly.
        assertEquals(UNKNOWN, category(null, packageName = "org.chromium.webapkx"))
    }

    @Test
    fun sideloaded() {
        assertEquals(SIDELOADED, category("com.google.android.packageinstaller", source = PackageSource.LOCAL_FILE))
        assertEquals(SIDELOADED, category(null, "com.android.shell", PackageSource.OTHER))
        assertEquals(SIDELOADED, category(null, source = PackageSource.DOWNLOADED_FILE))
        assertEquals(SIDELOADED, category("com.example.otherstore", installerPreinstalled = false))
        // Boundary: a pre-installed installer that is on no list is the phone maker's or carrier's, not a sideload.
        assertEquals(PREINSTALLED_OR_OEM, category("com.example.otherstore", installerPreinstalled = true))
    }

    @Test
    fun unknown() {
        assertEquals(UNKNOWN, category(null))
        assertEquals(UNKNOWN, category(null, source = null))
        // Boundary: a hidden installer that Android reports as a store is still UNKNOWN, not APP_STORE.
        assertEquals(UNKNOWN, category(null, source = PackageSource.STORE))
    }

    /** Ambiguous input (no installer, hidden installer, unspecified or "other" source) never becomes SIDELOADED. */
    @Test
    fun ambiguousNeverBecomesSideloaded() {
        val ambiguous = listOf(
            category(null),
            category(null, null, null),
            category(null, null, PackageSource.OTHER),
            category(null, null, PackageSource.STORE),
            category(null, "com.example.hidden", PackageSource.UNSPECIFIED),
            category("com.example.hidden", installerPreinstalled = null),
        )
        ambiguous.forEach { assertEquals(UNKNOWN, it) }
    }

    @Test
    fun restoredAndUnknownAreNeverAppStore() {
        listOf(PackageSource.STORE, PackageSource.UNSPECIFIED, null).forEach { source ->
            assertEquals(RESTORED, category("com.sec.android.easyMover", source = source))
            assertEquals(UNKNOWN, category(null, source = source))
        }
    }

    @Test
    fun classifiesAnInstalledAppAndKeepsTheInstaller() {
        val source = InstallSourceClassifier.classify(AppSecurityTestData.app(installer = AppSecurityTestData.fromPlay))

        assertEquals(APP_STORE, source.category)
        assertEquals("com.android.vending", source.installerPackage)
    }
}
