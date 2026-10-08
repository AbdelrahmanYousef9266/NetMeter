package com.teckflame.netmeter.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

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
        deleteAppsIn(day, day)
        deleteDeviceIn(day, day)
        insertApps(apps)
        insertDevice(device)
    }

    /** Deletes every day before [day] in one transaction (retention, FR-TRAFFIC-007); returns the rows deleted. */
    @Transaction
    open suspend fun deleteBefore(day: Long): Int {
        if (day == Long.MIN_VALUE) return 0
        return deleteAppsIn(Long.MIN_VALUE, day - 1) + deleteDeviceIn(Long.MIN_VALUE, day - 1)
    }

    /**
     * Deletes every row of both tables, whatever its day value, in one transaction (FR-APP-005): the inclusive range
     * `Long.MIN_VALUE..Long.MAX_VALUE` covers every possible day.
     */
    @Transaction
    open suspend fun deleteAll() {
        deleteAppsIn(Long.MIN_VALUE, Long.MAX_VALUE)
        deleteDeviceIn(Long.MIN_VALUE, Long.MAX_VALUE)
    }

    /**
     * The first stored day of either table, or null when nothing is stored. Room re-runs it after every change to
     * either table, so the history screen also learns when the copy has written new days.
     */
    @Query("SELECT MIN(day) FROM (SELECT day FROM app_daily_usage UNION ALL SELECT day FROM device_daily_usage)")
    abstract fun firstDay(): Flow<Long?>

    @Query("SELECT * FROM app_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, app_key, network")
    abstract suspend fun appUsage(from: Long, toExclusive: Long): List<AppDailyUsageEntity>

    @Query("SELECT * FROM device_daily_usage WHERE day >= :from AND day < :toExclusive ORDER BY day, network")
    abstract suspend fun deviceUsage(from: Long, toExclusive: Long): List<DeviceDailyUsageEntity>

    @Insert
    protected abstract suspend fun insertApps(rows: List<AppDailyUsageEntity>)

    @Insert
    protected abstract suspend fun insertDevice(rows: List<DeviceDailyUsageEntity>)

    /** Deletes the days from [from] to [toInclusive], both included. */
    @Query("DELETE FROM app_daily_usage WHERE day >= :from AND day <= :toInclusive")
    protected abstract suspend fun deleteAppsIn(from: Long, toInclusive: Long): Int

    @Query("DELETE FROM device_daily_usage WHERE day >= :from AND day <= :toInclusive")
    protected abstract suspend fun deleteDeviceIn(from: Long, toInclusive: Long): Int
}
