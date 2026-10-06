package com.teckflame.netmeter.core.data.source.usage

import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageState

/**
 * Converts Android's usage values into domain values (FR-TRAFFIC-003..005, -009). Pure Kotlin, JVM-tested.
 * Platform constants are literals here; UsageMappersTest checks each one against the SDK.
 */
internal object UsageMappers {
    /** `ConnectivityManager.TYPE_MOBILE` and `TYPE_WIFI` (deprecated as network-type checks, still the query keys). */
    const val TYPE_MOBILE = 0
    const val TYPE_WIFI = 1

    /** `NetworkStats.Bucket.STATE_FOREGROUND`. `STATE_DEFAULT` (1) is "usage not accounted for in any other state". */
    const val STATE_FOREGROUND = 2

    /** `NetworkStats.Bucket` special UIDs and `android.os.Process` app UID range. */
    const val UID_REMOVED = -4
    const val UID_TETHERING = -5
    const val FIRST_APPLICATION_UID = 10_000

    /** AOSP `UserHandle.PER_USER_RANGE`: a UID is `userId * 100000 + appId` (`UserHandle.getAppId` is not public). */
    const val PER_USER_RANGE = 100_000

    /** `AppOpsManager.MODE_*`. */
    const val MODE_ALLOWED = 0
    const val MODE_DEFAULT = 3
    const val MODE_FOREGROUND = 4

    fun networkType(network: UsageNetwork): Int = when (network) {
        UsageNetwork.WIFI -> TYPE_WIFI
        UsageNetwork.MOBILE -> TYPE_MOBILE
    }

    /** Foreground as Android records it; everything else is background, as in Android's own data-usage screen. */
    fun toDomain(bucket: RawUsageBucket, network: UsageNetwork) = UidUsage(
        uid = bucket.uid,
        network = network,
        state = if (bucket.state == STATE_FOREGROUND) UsageState.FOREGROUND else UsageState.BACKGROUND,
        bytes = ByteCounts(
            downloadBytes = bucket.rxBytes.coerceAtLeast(0),
            uploadBytes = bucket.txBytes.coerceAtLeast(0),
        ),
    )

    /**
     * `MODE_ALLOWED` grants access. `MODE_FOREGROUND` too: NetMeter queries only while a screen is visible.
     * `MODE_DEFAULT` means "use the default security check", so the permission check decides. `MODE_IGNORED` and
     * `MODE_ERRORED` (and any unknown mode) do not grant access.
     */
    fun usageAccess(mode: Int, permissionGranted: () -> Boolean): UsageAccess = when (mode) {
        MODE_ALLOWED, MODE_FOREGROUND -> UsageAccess.GRANTED
        MODE_DEFAULT -> if (permissionGranted()) UsageAccess.GRANTED else UsageAccess.NOT_GRANTED
        else -> UsageAccess.NOT_GRANTED
    }

    /**
     * The identity of a UID that needs no package lookup, or null when the packages decide (an app UID).
     * Removed apps and tethering have their own UIDs; other negative UIDs and system app IDs (below 10000, for
     * example `Process.SYSTEM_UID` 1000) are system components.
     */
    fun categoryOf(uid: Int): AppIdentity? = when {
        uid == UID_REMOVED -> AppIdentity.RemovedApp
        uid == UID_TETHERING -> AppIdentity.Tethering
        uid < 0 || uid % PER_USER_RANGE < FIRST_APPLICATION_UID -> AppIdentity.SystemComponent
        else -> null
    }

    /** An app UID: one visible package is a named app; several are a shared UID; none is an app NetMeter can't see. */
    fun appIdentity(packages: List<RawPackage>): AppIdentity = when (packages.size) {
        0 -> AppIdentity.NotVisible
        1 -> packages.single().let { AppIdentity.App(it.packageName, it.label) }
        else -> AppIdentity.SystemComponent
    }
}
