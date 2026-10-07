package com.teckflame.netmeter.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity

/*
 * Schema version 1 (ADR-0014, OD-038). DC-3 data, daily totals only: no UID, no app name, no icon, nothing finer
 * than a day. The primary keys start with `day`, so range queries and deletes by day use the primary-key index.
 */

/**
 * One app's usage for one local day on one network.
 *
 * @property day the local date in the zone current when the day was copied, as `LocalDate.toEpochDay()`.
 * @property appKey `pkg:<package name>` or `cat:<category>` (see `:core:data` mapping).
 * @property network 0 Wi-Fi, 1 mobile data.
 */
@Entity(tableName = "app_daily_usage", primaryKeys = ["day", "app_key", "network"])
data class AppDailyUsageEntity(
    val day: Long,
    @ColumnInfo(name = "app_key") val appKey: String,
    val network: Int,
    @ColumnInfo(name = "fg_rx_bytes") val foregroundReceived: Long,
    @ColumnInfo(name = "fg_tx_bytes") val foregroundSent: Long,
    @ColumnInfo(name = "bg_rx_bytes") val backgroundReceived: Long,
    @ColumnInfo(name = "bg_tx_bytes") val backgroundSent: Long,
)

/** Whole-device usage for one local day on one network (same `day` and `network` encoding). */
@Entity(tableName = "device_daily_usage", primaryKeys = ["day", "network"])
data class DeviceDailyUsageEntity(
    val day: Long,
    val network: Int,
    @ColumnInfo(name = "rx_bytes") val received: Long,
    @ColumnInfo(name = "tx_bytes") val sent: Long,
)
