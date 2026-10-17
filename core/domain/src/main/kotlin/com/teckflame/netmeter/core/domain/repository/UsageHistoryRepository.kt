package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * NetMeter's stored usage history (Room, `:core:database`; ADR-0014). Implemented in `:core:data`.
 * Nothing here reads Android's records: the copy uses [AppUsageRepository].
 */
interface UsageHistoryRepository {
    /** Stores [record], replacing anything already stored for its day, in one transaction (idempotent). */
    suspend fun replaceDay(record: DayRecord)

    /**
     * Deletes every day before [day] (retention, FR-TRAFFIC-007). The Room implementation also erases the deleted
     * rows from its files (PRIV-CTRL-005); an erase that cannot finish is retried at the next purge and never undoes
     * the deletion.
     */
    suspend fun deleteBefore(day: LocalDate)

    /**
     * Deletes all stored history (FR-APP-005) and leaves none of it in the storage files (PRIV-CTRL-005): the Room
     * implementation vacuums the database and truncates its write-ahead log to 0 bytes. V0.9 (schema 4): it also
     * deletes every baseline anchor and first-seen time (they derive from the history and the scans), before the
     * erase, so the same `VACUUM` removes them from the file.
     */
    suspend fun deleteAll()

    /** Stored per-app rows for days in `[from, toExclusive)`. */
    suspend fun appUsage(from: LocalDate, toExclusive: LocalDate): List<DailyAppUsage>

    /** Stored whole-device rows for days in `[from, toExclusive)`. */
    suspend fun deviceUsage(from: LocalDate, toExclusive: LocalDate): List<DailyDeviceUsage>

    /** The first stored day, or null when nothing is stored; emits again after every change to the history. */
    fun firstStoredDay(): Flow<LocalDate?>

    /**
     * V0.9 (FR-BASELINE-001): background bytes sent per app and day in `[from, toExclusive)`, summed over networks,
     * package rows only (category rows left out). The Room implementation runs **one** grouped SQL query; this default
     * computes the same from [appUsage] (fakes, tests).
     */
    suspend fun backgroundSentPerDay(from: LocalDate, toExclusive: LocalDate): List<AppDaySent> =
        appUsage(from, toExclusive)
            .mapNotNull { row -> (row.app as? AppKey.Package)?.let { it.packageName to row } }
            .groupBy({ (name, row) -> name to row.day.toEpochDay() }, { (_, row) -> row.background.uploadBytes })
            .map { (key, sent) -> AppDaySent(key.first, key.second, sent.sum()) }
            .sortedWith(compareBy({ it.packageName }, { it.epochDay }))

    /**
     * V0.9 (V0.9 Plan §2): each app's first stored day before [toExclusive] (package rows only), as epoch days: the
     * app's anchor when no reset or signer change moved it. The default computes it from [appUsage].
     */
    suspend fun firstStoredDayPerApp(toExclusive: LocalDate): Map<String, Long> = appUsage(LocalDate.MIN, toExclusive)
        .mapNotNull { row -> (row.app as? AppKey.Package)?.let { it.packageName to row.day.toEpochDay() } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, days) -> days.min() }
}
