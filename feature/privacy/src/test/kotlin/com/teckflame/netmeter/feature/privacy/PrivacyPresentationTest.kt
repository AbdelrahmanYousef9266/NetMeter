package com.teckflame.netmeter.feature.privacy

import com.teckflame.netmeter.core.domain.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V05-013 (logic; FR-PRIVACY-001, -002, OD-048, OD-054): the two groups in the plan's order, counts per
 * capability, rows by API level, "not available" rows, the pre-installed section, the background-location note,
 * "default" with the permission listed as allowed, every capability named, and the settings pages (§8.4).
 */
class PrivacyPresentationTest {
    private fun scanned(app: InstalledApp): ScannedApp {
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, AppSecurityRules.evaluate(app, source, scanTime))
    }

    private val reader = app(
        packageName = "com.example.reader",
        specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS) +
            (SpecialAccess.OVERLAY to AccessState.DEFAULT_WITH_PERMISSION),
        granted = setOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION"),
    )
    private val camera = app(
        packageName = "com.example.camera",
        preinstalled = true,
        granted = setOf("android.permission.CAMERA", "android.permission.ACCESS_COARSE_LOCATION"),
    )
    private val view = GetCapabilityViewUseCase()(AppScan(scanTime, listOf(scanned(reader), scanned(camera)), 2))

    @Test
    fun specialAccessThenPermissionsWithCounts() {
        val overview = view.toOverview(sdkInt = 36)

        assertEquals(
            SpecialAccess.entries.map { Capability.Special(it) },
            overview.specialAccess.map { it.capability },
        )
        val counts = overview.specialAccess.associate { (it.capability as Capability.Special).access to it.count }
        assertEquals(1, counts[SpecialAccess.ACCESSIBILITY])
        assertEquals(1, counts[SpecialAccess.NOTIFICATION_ACCESS])
        assertEquals("OD-054: default with the permission is allowed", 1, counts[SpecialAccess.OVERLAY])
        assertEquals(0, counts[SpecialAccess.DEVICE_ADMIN])
        val permissions = overview.permissions.associate { (it.capability as Capability.Permission).group to it.count }
        assertEquals(1, permissions[PermissionGroup.CAMERA])
        assertEquals("fine, coarse, or background location", 2, permissions[PermissionGroup.LOCATION])
        assertTrue(overview.privacyDashboardHint)
    }

    @Test
    fun permissionRowsFollowTheApiLevel() {
        fun rows(sdk: Int) = view.toOverview(sdk).permissions.map { (it.capability as Capability.Permission).group }

        val api29 = rows(29)
        assertTrue(PermissionGroup.FILES in api29)
        assertFalse(PermissionGroup.NEARBY_DEVICES in api29)
        assertFalse(PermissionGroup.PHOTOS_AND_VIDEOS in api29)
        assertFalse(PermissionGroup.NOTIFICATIONS in api29)
        assertTrue(PermissionGroup.NEARBY_DEVICES in rows(31))
        val api33 = rows(33)
        assertFalse(PermissionGroup.FILES in api33)
        assertTrue(PermissionGroup.PHOTOS_AND_VIDEOS in api33)
        assertTrue(PermissionGroup.MUSIC_AND_AUDIO in api33)
        assertTrue(PermissionGroup.NOTIFICATIONS in api33)
        listOf(29, 31, 33, 36).forEach { assertFalse(PermissionGroup.BACKGROUND_LOCATION in rows(it)) }
        assertFalse("Privacy dashboard from Android 12", view.toOverview(30).privacyDashboardHint)
    }

    @Test
    fun unreadableAccessIsAnUnreadableRowWithNoApps() {
        val states = access() + (SpecialAccess.INSTALL_UNKNOWN_APPS to AccessState.NOT_AVAILABLE)
        val unreadable = app(specialAccess = states)
        val view = GetCapabilityViewUseCase()(AppScan(scanTime, listOf(scanned(unreadable)), 0))

        val row = view.toOverview(36).specialAccess.single {
            it.capability == Capability.Special(SpecialAccess.INSTALL_UNKNOWN_APPS)
        }
        assertFalse(row.readable)
        assertFalse(view.appsOf(row.capability).readable)
    }

    @Test
    fun appListsSplitPreInstalledAppsAndNoteBackgroundLocation() {
        val location = view.appsOf(Capability.Permission(PermissionGroup.LOCATION))

        assertEquals(listOf(CapabilityApp("com.example.reader", inBackground = true)), location.apps)
        assertEquals(listOf(CapabilityApp("com.example.camera", inBackground = false)), location.preinstalled)
        val camera = view.appsOf(Capability.Permission(PermissionGroup.CAMERA))
        assertTrue(camera.apps.isEmpty())
        assertEquals(1, camera.all.size)
        val overlay = view.appsOf(Capability.Special(SpecialAccess.OVERLAY))
        assertEquals("OD-054", listOf("com.example.reader"), overlay.apps.map { it.packageName })
        assertTrue(view.appsOf(Capability.Special(SpecialAccess.DEVICE_ADMIN)).all.isEmpty())
    }

    @Test
    fun keysRoundTripAndUnknownKeysAreRejected() {
        val all = SpecialAccess.entries.map { Capability.Special(it) } +
            PermissionGroup.entries.map { Capability.Permission(it) }
        all.forEach { assertEquals(it, Capability.fromKey(it.key)) }
        assertNull(Capability.fromKey("special:NOPE"))
        assertNull(Capability.fromKey("other:CAMERA"))
    }

    @Test
    fun everyCapabilityHasWordsAndSettingsPagesFallBackToTheAppList() {
        val all = SpecialAccess.entries.map { Capability.Special(it) } +
            PermissionGroup.entries.map { Capability.Permission(it) }
        all.forEach { capability ->
            capability.nameRes()
            capability.aboutRes()
            val actions = capability.settingsActions()
            assertEquals("$capability label and page go together", actions.isEmpty(), capability.openRes() == null)
            if (actions.isNotEmpty()) assertEquals("android.settings.APPLICATION_SETTINGS", actions.last())
        }
        assertEquals(
            listOf("android.settings.ACCESSIBILITY_SETTINGS", "android.settings.APPLICATION_SETTINGS"),
            Capability.Special(SpecialAccess.ACCESSIBILITY).settingsActions(),
        )
        assertEquals(
            "android.settings.action.MANAGE_OVERLAY_PERMISSION",
            Capability.Special(SpecialAccess.OVERLAY).settingsActions().first(),
        )
        assertEquals(
            "android.settings.USAGE_ACCESS_SETTINGS",
            Capability.Special(SpecialAccess.USAGE_ACCESS).settingsActions().first(),
        )
        assertTrue("No public page", Capability.Special(SpecialAccess.DEVICE_ADMIN).settingsActions().isEmpty())
        assertTrue("No public page", Capability.Permission(PermissionGroup.CAMERA).settingsActions().isEmpty())
        assertEquals(
            R.string.feature_privacy_about_accessibility,
            Capability.Special(SpecialAccess.ACCESSIBILITY).aboutRes(),
        )
    }
}
