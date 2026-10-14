package com.teckflame.netmeter.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query

/**
 * V0.9 (FR-BASELINE-001, V0.9 Plan §2): the read-only queries of the behavioural baseline over the stored history
 * (`app_daily_usage`, no table of its own and no schema change). Every function suspends and runs on the database's
 * query context. Days are `LocalDate.toEpochDay()`; ranges are `[from, toExclusive)`.
 */
@Dao
interface BaselineDao {
    /**
     * V0.9 (FR-BASELINE-001, RISK-070): background bytes sent per app and day in `[from, toExclusive)`, **summed over
     * networks**, package rows only (category rows are never matched to an app). One grouped query for all apps; the
     * primary key starts with `day`, so the range uses its index (no schema change).
     */
    @Query(
        "SELECT app_key, day, SUM(bg_tx_bytes) AS sent FROM app_daily_usage " +
            "WHERE day >= :from AND day < :toExclusive AND app_key LIKE 'pkg:%' " +
            "GROUP BY app_key, day ORDER BY app_key, day",
    )
    suspend fun backgroundSentPerDay(from: Long, toExclusive: Long): List<AppDaySentRow>

    /** V0.9: each app's first stored day before [toExclusive], package rows only (B-01's default anchor). */
    @Query(
        "SELECT app_key, MIN(day) AS first_day FROM app_daily_usage " +
            "WHERE day < :toExclusive AND app_key LIKE 'pkg:%' GROUP BY app_key",
    )
    suspend fun firstDayPerApp(toExclusive: Long): List<AppFirstDayRow>
}

/** One row of [BaselineDao.backgroundSentPerDay]: an app key, an epoch day, and the background bytes sent that day. */
data class AppDaySentRow(@ColumnInfo(name = "app_key") val appKey: String, val day: Long, val sent: Long)

/** One row of [BaselineDao.firstDayPerApp]: an app key and its first stored epoch day. */
data class AppFirstDayRow(
    @ColumnInfo(name = "app_key") val appKey: String,
    @ColumnInfo(name = "first_day") val firstDay: Long,
)
