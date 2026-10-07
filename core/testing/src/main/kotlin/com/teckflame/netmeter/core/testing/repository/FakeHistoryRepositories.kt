package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * In-memory [UsageHistoryRepository] with the same contract as the Room one: [replaceDay] replaces a whole day.
 * [writes] counts day writes, so tests can check that a second copy writes nothing.
 */
class FakeUsageHistoryRepository : UsageHistoryRepository {
    private val days = sortedMapOf<LocalDate, DayRecord>()

    // (first day, change count): emits after every change, like Room's query flow.
    private val firstDay = MutableStateFlow<Pair<LocalDate?, Int>>(null to 0)

    /** When set, [appUsage] throws it, the way a database error would. */
    var readFailure: Throwable? = null

    var writes = 0
        private set

    /** When set, the next [deleteAll] throws it and deletes nothing, the way a crash would. */
    var failNextDeleteAll: Throwable? = null

    /** Stored days, oldest first. */
    val storedDays: List<LocalDate> get() = days.keys.toList()

    fun record(day: LocalDate): DayRecord? = days[day]

    override suspend fun replaceDay(record: DayRecord) {
        writes++
        days[record.day] = record
        changed()
    }

    override suspend fun deleteBefore(day: LocalDate) {
        days.headMap(day).clear()
        changed()
    }

    override suspend fun deleteAll() {
        failNextDeleteAll?.let {
            failNextDeleteAll = null
            throw it
        }
        days.clear()
        changed()
    }

    override suspend fun appUsage(from: LocalDate, toExclusive: LocalDate): List<DailyAppUsage> {
        readFailure?.let { throw it }
        return days.subMap(from, toExclusive).values.flatMap { it.apps }
    }

    override suspend fun deviceUsage(from: LocalDate, toExclusive: LocalDate): List<DailyDeviceUsage> =
        days.subMap(from, toExclusive).values.flatMap { it.device }

    override fun firstStoredDay(): Flow<LocalDate?> = firstDay.map { it.first }

    private fun changed() {
        firstDay.update { (_, changes) -> days.keys.firstOrNull() to changes + 1 }
    }
}

/** In-memory [HistorySettingsRepository]. */
class FakeHistorySettingsRepository(initial: HistorySettings = HistorySettings()) : HistorySettingsRepository {
    private val state = MutableStateFlow(initial)

    val value: HistorySettings get() = state.value

    /** When set, the next [update] throws it and changes nothing, the way an interrupted write would. */
    var failNextUpdate: Throwable? = null

    override fun settings(): Flow<HistorySettings> = state

    override suspend fun current(): HistorySettings = state.value

    override suspend fun update(transform: (HistorySettings) -> HistorySettings) {
        failNextUpdate?.let {
            failNextUpdate = null
            throw it
        }
        state.update(transform)
    }
}
