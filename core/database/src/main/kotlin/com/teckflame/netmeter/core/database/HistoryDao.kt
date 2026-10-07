package com.teckflame.netmeter.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction

/**
 * Stored usage history (FR-TRAFFIC-006..008, FR-APP-005). Every function suspends, so no query can run on the
 * main thread; the database runs them on its query context (the I/O dispatcher, [NetMeterDatabase.build]).
 * Days are `LocalDate.toEpochDay()`; ranges are `[from, toExclusive)`.
 */
@Dao
abstract class HistoryDao {
    /** Replaces everything stored for [day] in one transaction, so a re-copied day is never duplicated. */
    @Transaction
    open suspend fun replaceDay(day: Long, apps: List<AppDailyUsageEntity>, device: List<DeviceDailyUsageEntity>) {
        require(day < Long.MAX_VALUE) { "Not a stored day: $day" }
        require(apps.all { it.day == day } && device.all { it.day == day }) { "Rows must belong to day $day" }
        deleteAppsIn(day, day + 1)
        deleteDeviceIn(day, day + 1)
        insertApps(apps)
        insertDevice(device)
    }

    /** Deletes every day before [day] in one transaction (retention, FR-TRAFFIC-007). */
    @Transaction
    open suspend fun deleteBefore(day: Long) {
        deleteAppsIn(Long.MIN_VALUE, day)
        deleteDeviceIn(Long.MIN_VALUE, day)
    }

    /** Deletes every row of both tables, whatever its day value, in one transaction (FR-APP-005). */
    @Transaction
    open suspend fun deleteAll() {
        deleteAllApps()
        deleteAllDevice()
    }

    @Query("SELECT * FROM app_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, app_key, network")
    abstract suspend fun appUsage(from: Long, toExclusive: Long): List<AppDailyUsageEntity>

    @Query("SELECT * FROM device_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, network")
    abstract suspend fun deviceUsage(from: Long, toExclusive: Long): List<DeviceDailyUsageEntity>

    @Insert
    protected abstract suspend fun insertApps(rows: List<AppDailyUsageEntity>)

    @Insert
    protected abstract suspend fun insertDevice(rows: List<DeviceDailyUsageEntity>)

    @Query("DELETE FROM app_daily_usage WHERE day >= :from AND day < :toExclusive")
    protected abstract suspend fun deleteAppsIn(from: Long, toExclusive: Long)

    @Query("DELETE FROM device_daily_usage WHERE day >= :from AND day < :toExclusive")
    protected abstract suspend fun deleteDeviceIn(from: Long, toExclusive: Long)

    @Query("DELETE FROM app_daily_usage")
    protected abstract suspend fun deleteAllApps()

    @Query("DELETE FROM device_daily_usage")
    protected abstract suspend fun deleteAllDevice()
}
