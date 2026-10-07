package com.teckflame.netmeter.core.domain.model.traffic

import com.teckflame.netmeter.core.domain.model.network.Fact
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** A time range with an inclusive start and exclusive end. */
data class TimeInterval(val start: Instant, val end: Instant)

/** The per-app ranges of FR-TRAFFIC-003. */
enum class UsageRange {
    /** Local midnight (in the device time zone) to now. */
    TODAY,

    /** Exactly 24 hours before now to now. */
    LAST_24_HOURS,
    ;

    fun interval(now: Instant, zone: ZoneId): TimeInterval = when (this) {
        TODAY -> TimeInterval(now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant(), now)
        LAST_24_HOURS -> TimeInterval(now.minus(Duration.ofHours(HOURS_PER_DAY)), now)
    }

    private companion object {
        const val HOURS_PER_DAY = 24L
    }
}

/** Whether NetMeter may read per-app data usage (Usage Access, ADR-0013). */
enum class UsageAccess { GRANTED, NOT_GRANTED }

/** The network type of a per-app usage record. */
enum class UsageNetwork { WIFI, MOBILE }

/** Foreground or background usage, as Android records it (FR-TRAFFIC-004). */
enum class UsageState { FOREGROUND, BACKGROUND }

/** One per-app usage record for an interval, as Android reports it: one UID, network type, and state. */
data class UidUsage(val uid: Int, val network: UsageNetwork, val state: UsageState, val bytes: ByteCounts)

/** Whole-device usage for an interval, including other users and profiles. */
data class DeviceUsage(val wifi: ByteCounts, val mobile: ByteCounts)

/**
 * Who a usage row belongs to (FR-TRAFFIC-009, OD-023). Only apps NetMeter can see (launcher apps) have a name;
 * everything else gets an honest category, never a raw UID.
 */
sealed interface AppIdentity {
    data class App(val packageName: String, val label: String) : AppIdentity

    /** System UIDs (below the first app UID) and UIDs shared by several packages. */
    data object SystemComponent : AppIdentity

    /** Apps that were removed after using data (`NetworkStats.Bucket.UID_REMOVED`). */
    data object RemovedApp : AppIdentity

    /** Hotspot and tethering (`NetworkStats.Bucket.UID_TETHERING`). */
    data object Tethering : AppIdentity

    /** An app NetMeter cannot see (no launcher activity, so outside its `<queries>`). */
    data object NotVisible : AppIdentity
}

/** Usage split by network and state. */
data class UsageSplit(
    val wifiForeground: ByteCounts = ByteCounts.ZERO,
    val wifiBackground: ByteCounts = ByteCounts.ZERO,
    val mobileForeground: ByteCounts = ByteCounts.ZERO,
    val mobileBackground: ByteCounts = ByteCounts.ZERO,
) {
    val wifi: ByteCounts get() = wifiForeground + wifiBackground
    val mobile: ByteCounts get() = mobileForeground + mobileBackground
    val foreground: ByteCounts get() = wifiForeground + mobileForeground
    val background: ByteCounts get() = wifiBackground + mobileBackground
    val total: ByteCounts get() = wifi + mobile

    operator fun plus(other: UsageSplit) = UsageSplit(
        wifiForeground = wifiForeground + other.wifiForeground,
        wifiBackground = wifiBackground + other.wifiBackground,
        mobileForeground = mobileForeground + other.mobileForeground,
        mobileBackground = mobileBackground + other.mobileBackground,
    )
}

/**
 * One row of the App usage screen.
 *
 * @property uidCount how many UIDs the row combines (category rows can combine several).
 */
data class AppUsageRow(val identity: AppIdentity, val usage: UsageSplit, val uidCount: Int)

/** Result of a per-app usage query (FR-TRAFFIC-003, -005). */
sealed interface AppUsageResult {
    /** Usage Access is not granted (or was revoked): nothing was queried. */
    data object NotGranted : AppUsageResult

    /** Android could not provide the data. */
    data object Unavailable : AppUsageResult

    /** Rows sorted by total usage, largest first; rows without usage are left out. */
    data class Report(
        val range: UsageRange,
        val interval: TimeInterval,
        val rows: List<AppUsageRow>,
        val device: Fact<DeviceUsage>,
    ) : AppUsageResult
}
