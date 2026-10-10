package com.teckflame.netmeter.core.data.source.appsecurity

import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers.MODE_ALLOWED
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers.MODE_DEFAULT
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers.MODE_ERRORED
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers.MODE_FOREGROUND
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers.MODE_IGNORED
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * TC-V05-008 (JVM part; FR-APPSEC-001, -002, OD-042, OD-053, probes P12-P14): the mappings from what Android gives
 * to the domain model, including each API-level branch of the install source.
 */
class AppSecurityMappersTest {
    private val unreadable = Result.failure<Nothing>(SecurityException("refused"))

    @Test
    fun preinstalledAndDebuggableFlags() {
        assertTrue(AppSecurityMappers.isPreinstalled(AppSecurityMappers.FLAG_SYSTEM))
        assertTrue(AppSecurityMappers.isPreinstalled(AppSecurityMappers.FLAG_UPDATED_SYSTEM_APP))
        assertFalse(AppSecurityMappers.isPreinstalled(AppSecurityMappers.FLAG_DEBUGGABLE))
        val debuggableSystem = AppSecurityMappers.FLAG_DEBUGGABLE or AppSecurityMappers.FLAG_SYSTEM
        assertTrue(AppSecurityMappers.isDebuggable(debuggableSystem))
        assertFalse(AppSecurityMappers.isDebuggable(0))
    }

    @Test
    fun componentListsGivePackages() {
        val setting = "com.a/com.a.Service:com.b/.Listener: com.a/com.a.Other "

        assertEquals(setOf("com.a", "com.b"), AppSecurityMappers.packagesInComponentList(setting))
        assertEquals(emptySet<String>(), AppSecurityMappers.packagesInComponentList(null))
        assertEquals(emptySet<String>(), AppSecurityMappers.packagesInComponentList(""))
    }

    @Test
    fun membershipIsOnOffOrNotAvailable() {
        val readable = Result.success(setOf("com.a"))

        assertEquals(AccessState.ON, AppSecurityMappers.membership(readable, "com.a"))
        assertEquals(AccessState.OFF, AppSecurityMappers.membership(readable, "com.b"))
        assertEquals(AccessState.NOT_AVAILABLE, AppSecurityMappers.membership(unreadable, "com.a"))
    }

    @Test
    fun opModesFollowTheEffectiveMode() {
        fun access(mode: Int, granted: Boolean = false, follows: Boolean = true) =
            AppSecurityMappers.opAccess(Result.success(mode), granted, follows)

        assertEquals(AccessState.ON, access(MODE_ALLOWED))
        assertEquals(AccessState.ON, access(MODE_FOREGROUND))
        assertEquals(AccessState.OFF, access(MODE_IGNORED))
        assertEquals(AccessState.OFF, access(MODE_ERRORED))
        // "Default": Android decides by the permission for Usage Access and overlay; its own state, counted as
        // allowed (OD-054).
        assertEquals(AccessState.DEFAULT_WITH_PERMISSION, access(MODE_DEFAULT, granted = true))
        assertEquals(AccessState.OFF, access(MODE_DEFAULT, granted = false))
        // Install unknown apps needs an explicit allow.
        assertEquals(AccessState.OFF, access(MODE_DEFAULT, granted = true, follows = false))
        assertEquals(AccessState.NOT_AVAILABLE, AppSecurityMappers.opAccess(unreadable, true, true))
    }

    @Test
    fun booleanAccess() {
        assertEquals(AccessState.ON, AppSecurityMappers.booleanAccess(Result.success(true)))
        assertEquals(AccessState.OFF, AppSecurityMappers.booleanAccess(Result.success(false)))
        assertEquals(AccessState.NOT_AVAILABLE, AppSecurityMappers.booleanAccess(Result.failure(IOException())))
    }

    private val preinstalled = mapOf("com.android.vending" to true, "com.example.store" to false)

    /** API 29: the installer only; an initiating package or a package source is never claimed. */
    @Test
    fun installSourceOnApi29() {
        val raw = RawInstallSource(29, "com.android.vending", initiating = "com.android.shell", packageSource = 3)

        assertEquals(
            InstallerInfo("com.android.vending", null, null, true),
            AppSecurityMappers.installerInfo(raw, preinstalled),
        )
    }

    /** API 30-32: installer and initiating package; no package source yet. */
    @Test
    fun installSourceOnApi30To32() {
        listOf(30, 31, 32).forEach { sdk ->
            val raw = RawInstallSource(sdk, null, "com.android.shell", packageSource = 1)

            val expected = InstallerInfo(null, "com.android.shell", null, null)
            assertEquals(expected, AppSecurityMappers.installerInfo(raw, preinstalled))
        }
    }

    /** API 33+: also the package source, mapped to the domain values 0-4; an unknown value is null. */
    @Test
    fun installSourceOnApi33AndLater() {
        val expected = listOf(
            PackageSource.UNSPECIFIED,
            PackageSource.OTHER,
            PackageSource.STORE,
            PackageSource.LOCAL_FILE,
            PackageSource.DOWNLOADED_FILE,
        )
        expected.forEachIndexed { value, source ->
            val raw = RawInstallSource(36, "com.example.store", "com.example.store", value)
            assertEquals(
                InstallerInfo("com.example.store", "com.example.store", source, false),
                AppSecurityMappers.installerInfo(raw, preinstalled),
            )
        }
        val unknownSource = AppSecurityMappers.installerInfo(RawInstallSource(33, null, null, 9), preinstalled)
        assertEquals(null, unknownSource.packageSource)
    }

    /** A hidden or unknown installer is never given a pre-installed flag; nothing readable gives an empty installer. */
    @Test
    fun hiddenInstallerAndUnreadableSource() {
        val hiddenRaw = RawInstallSource(36, "com.hidden.installer", null, 2)
        val hidden = AppSecurityMappers.installerInfo(hiddenRaw, preinstalled)

        assertEquals(null, hidden.installerPreinstalled)
        assertEquals(InstallerInfo(installingPackage = null), AppSecurityMappers.installerInfo(null, preinstalled))
        val blank = AppSecurityMappers.installerInfo(RawInstallSource(36, " ", "", 0), preinstalled)
        assertEquals(null, blank.installingPackage)
    }

    @Test
    fun signerDigestsAreSha256Hex() {
        val digests = AppSecurityMappers.signerDigests(listOf("abc".toByteArray(), ByteArray(0)))

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digests[0])
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", digests[1])
    }
}
