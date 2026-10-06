package com.teckflame.netmeter.core.data.source.usage

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Android's recorded per-app and device usage. An interface so the repository can be tested without Android. */
internal interface NetworkStatsDataSource {
    /**
     * Usage per UID and state for [networkType] (`ConnectivityManager.TYPE_*` value) between the two times, for
     * the current user. Blocking. Throws `SecurityException` without Usage Access.
     */
    fun querySummary(networkType: Int, startMillis: Long, endMillis: Long): List<RawUsageBucket>

    /** Whole-device usage for [networkType]; null if Android returns none. Blocking. Throws without Usage Access. */
    fun querySummaryForDevice(networkType: Int, startMillis: Long, endMillis: Long): RawUsageBucket?
}

/**
 * [NetworkStatsDataSource] over `NetworkStatsManager` (FR-TRAFFIC-003, ADR-0013). Summary queries only: Android
 * aggregates over the interval and interpolates partial 2-hour periods. The subscriber ID is always null, which
 * from Android 10 returns usage for all mobile networks without a phone-state permission. Every result is closed
 * after reading. Nothing is stored or logged.
 */
internal class AndroidNetworkStatsDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : NetworkStatsDataSource {
    private val manager: NetworkStatsManager
        get() = context.getSystemService(NetworkStatsManager::class.java)

    override fun querySummary(networkType: Int, startMillis: Long, endMillis: Long): List<RawUsageBucket> =
        manager.querySummary(networkType, null, startMillis, endMillis).use { stats ->
            val bucket = NetworkStats.Bucket()
            buildList {
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    add(RawUsageBucket(bucket.uid, bucket.state, bucket.rxBytes, bucket.txBytes))
                }
            }
        }

    override fun querySummaryForDevice(networkType: Int, startMillis: Long, endMillis: Long): RawUsageBucket? =
        manager.querySummaryForDevice(networkType, null, startMillis, endMillis)
            ?.let { RawUsageBucket(it.uid, it.state, it.rxBytes, it.txBytes) }
}
