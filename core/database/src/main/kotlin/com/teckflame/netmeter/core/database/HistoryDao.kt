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
        require(apps.all { it.day == day } && device.all { it.day == day }) { "Rows must belong to day $day" }
        deleteAppDay(day)
        deleteDeviceDay(day)
        insertApps(apps)
        insertDevice(device)
    }

    /** Deletes every day before [day] in one transaction (retention, FR-TRAFFIC-007). */
    @Transaction
    open suspend fun deleteBefore(day: Long) {
        deleteAppsBefore(day)
        deleteDeviceBefore(day)
    }

    /** Deletes all history in one transaction (FR-APP-005): every day is before `Long.MAX_VALUE`. */
    @Transaction
    open suspend fun deleteAll() {
        deleteBefore(Long.MAX_VALUE)
    }

    @Query("SELECT * FROM app_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, app_key, network")
    abstract suspend fun appUsage(from: Long, toExclusive: Long): List<AppDailyUsageEntity>

    @Query("SELECT * FROM device_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, network")
    abstract suspend fun deviceUsage(from: Long, toExclusive: Long): List<DeviceDailyUsageEntity>

    @Insert
    protected abstract suspend fun insertApps(rows: List<AppDailyUsageEntity>)

    @Insert
    protected abstract suspend fun insertDevice(rows: List<DeviceDailyUsageEntity>)

    @Query("DELETE FROM app_daily_usage WHERE day = :day")
    protected abstract suspend fun deleteAppDay(day: Long)

    @Query("DELETE FROM device_daily_usage WHERE day = :day")
    protected abstract suspend fun deleteDeviceDay(day: Long)

    @Query("DELETE FROM app_daily_usage WHERE day < :day")
    protected abstract suspend fun deleteAppsBefore(day: Long)

    @Query("DELETE FROM device_daily_usage WHERE day < :day")
    protected abstract suspend fun deleteDeviceBefore(day: Long)
}
