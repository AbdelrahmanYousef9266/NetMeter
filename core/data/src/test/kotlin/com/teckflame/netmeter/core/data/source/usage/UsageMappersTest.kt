package com.teckflame.netmeter.core.data.source.usage

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.net.ConnectivityManager
import android.os.Process
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TC-V03-003, -004 (FR-TRAFFIC-003..005, -009): Android usage values become domain values; literals match the SDK. */
class UsageMappersTest {
    @Test
    @Suppress("DEPRECATION") // TYPE_* are deprecated for network checks but are the documented query keys.
    fun literalsEqualTheSdkConstants() {
        assertEquals(ConnectivityManager.TYPE_MOBILE, UsageMappers.TYPE_MOBILE)
        assertEquals(ConnectivityManager.TYPE_WIFI, UsageMappers.TYPE_WIFI)
        assertEquals(NetworkStats.Bucket.STATE_FOREGROUND, UsageMappers.STATE_FOREGROUND)
        assertEquals(NetworkStats.Bucket.UID_REMOVED, UsageMappers.UID_REMOVED)
        assertEquals(NetworkStats.Bucket.UID_TETHERING, UsageMappers.UID_TETHERING)
        assertEquals(Process.FIRST_APPLICATION_UID, UsageMappers.FIRST_APPLICATION_UID)
        assertEquals(AppOpsManager.MODE_ALLOWED, UsageMappers.MODE_ALLOWED)
        assertEquals(AppOpsManager.MODE_DEFAULT, UsageMappers.MODE_DEFAULT)
        assertEquals(AppOpsManager.MODE_FOREGROUND, UsageMappers.MODE_FOREGROUND)
    }

    @Test
    fun foregroundAndEverythingElseAsBackground() {
        val foreground = RawUsageBucket(10_100, NetworkStats.Bucket.STATE_FOREGROUND, 1_000, 100)
        val default = RawUsageBucket(10_100, NetworkStats.Bucket.STATE_DEFAULT, 50, 5)

        assertEquals(
            UidUsage(10_100, UsageNetwork.WIFI, UsageState.FOREGROUND, ByteCounts(1_000, 100)),
            UsageMappers.toDomain(foreground, UsageNetwork.WIFI),
        )
        assertEquals(UsageState.BACKGROUND, UsageMappers.toDomain(default, UsageNetwork.MOBILE).state)
    }

    @Test
    fun networkTypesForTheQueries() {
        assertEquals(UsageMappers.TYPE_WIFI, UsageMappers.networkType(UsageNetwork.WIFI))
        assertEquals(UsageMappers.TYPE_MOBILE, UsageMappers.networkType(UsageNetwork.MOBILE))
    }

    @Test
    fun appOpModes() {
        val noPermission = { false }

        assertEquals(UsageAccess.GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_ALLOWED, noPermission))
        assertEquals(UsageAccess.GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_FOREGROUND, noPermission))
        assertEquals(UsageAccess.NOT_GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_IGNORED) { true })
        assertEquals(UsageAccess.NOT_GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_ERRORED) { true })
        assertEquals(UsageAccess.NOT_GRANTED, UsageMappers.usageAccess(UNKNOWN_MODE) { true })
    }

    @Test
    fun defaultModeIsDecidedByThePermissionCheck() {
        assertEquals(UsageAccess.GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_DEFAULT) { true })
        assertEquals(UsageAccess.NOT_GRANTED, UsageMappers.usageAccess(AppOpsManager.MODE_DEFAULT) { false })
    }

    @Test
    fun specialUidsHaveHonestCategories() {
        assertEquals(AppIdentity.RemovedApp, UsageMappers.categoryOf(NetworkStats.Bucket.UID_REMOVED))
        assertEquals(AppIdentity.Tethering, UsageMappers.categoryOf(NetworkStats.Bucket.UID_TETHERING))
        assertEquals(AppIdentity.SystemComponent, UsageMappers.categoryOf(NetworkStats.Bucket.UID_ALL))
        assertEquals(AppIdentity.SystemComponent, UsageMappers.categoryOf(Process.SYSTEM_UID))
        assertEquals(AppIdentity.SystemComponent, UsageMappers.categoryOf(Process.FIRST_APPLICATION_UID - 1))
        // The same system app ID in another Android user (user 10).
        assertEquals(AppIdentity.SystemComponent, UsageMappers.categoryOf(10 * UsageMappers.PER_USER_RANGE + 1_000))
    }

    @Test
    fun appUidsAreDecidedByThePackages() {
        assertNull(UsageMappers.categoryOf(Process.FIRST_APPLICATION_UID))
        assertNull(UsageMappers.categoryOf(10 * UsageMappers.PER_USER_RANGE + 10_123))
    }

    @Test
    fun packagesGiveTheAppIdentity() {
        val browser = RawPackage("com.example.browser", "Browser")

        assertEquals(AppIdentity.App("com.example.browser", "Browser"), UsageMappers.appIdentity(listOf(browser)))
        assertEquals(AppIdentity.NotVisible, UsageMappers.appIdentity(emptyList()))
        assertEquals(
            AppIdentity.SystemComponent,
            UsageMappers.appIdentity(listOf(browser, RawPackage("com.example.other", "Other"))),
        )
    }

    private companion object {
        const val UNKNOWN_MODE = 99
    }
}
