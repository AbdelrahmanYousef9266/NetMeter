package com.teckflame.netmeter.core.domain.repository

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
     * implementation vacuums the database and truncates its write-ahead log to 0 bytes.
     */
    suspend fun deleteAll()

    /** Stored per-app rows for days in `[from, toExclusive)`. */
    suspend fun appUsage(from: LocalDate, toExclusive: LocalDate): List<DailyAppUsage>

    /** Stored whole-device rows for days in `[from, toExclusive)`. */
    suspend fun deviceUsage(from: LocalDate, toExclusive: LocalDate): List<DailyDeviceUsage>

    /** The first stored day, or null when nothing is stored; emits again after every change to the history. */
    fun firstStoredDay(): Flow<LocalDate?>
}
