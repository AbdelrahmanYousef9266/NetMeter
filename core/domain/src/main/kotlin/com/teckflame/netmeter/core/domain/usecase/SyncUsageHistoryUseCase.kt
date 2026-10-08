package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.history.toAppKey
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What one history copy did (OD-033). */
sealed interface HistorySyncResult {
    /** Usage Access is off: nothing was copied; stored days stay (OD-039). The purge still ran. */
    data object NotGranted : HistorySyncResult

    /** Finished. [stored] are the days written; [skippedEarliest] are days skipped as possibly incomplete. */
    data class Done(val stored: List<LocalDate>, val skippedEarliest: List<LocalDate>) : HistorySyncResult

    /** Android could not provide a day; [stored] were written before it stopped. The next open continues. */
    data class Interrupted(val stored: List<LocalDate>) : HistorySyncResult
}

/**
 * Copies completed days from Android's usage records into NetMeter's history when NetMeter is opened
 * (FR-TRAFFIC-006, OD-033, OD-037, OD-038, OD-039; V0.4 Plan §1.4). Never in the background (OD-034).
 *
 * Rules:
 * 1. **Purge first** ([PurgeExpiredHistoryUseCase]): days before retention and days on or before the history-start
 *    cutoff are deleted, every time, even without Usage Access (crash safety of delete all).
 * 2. **Usage Access** is checked; without it nothing is copied and stored days stay.
 * 3. **Day key:** the local date in the zone current at copy time; its range is that zone's real day (23 to 25
 *    hours), never a fixed 24 hours.
 * 4. **Window:** days from `max(day after the history-start cutoff's date, day after the copy-only floor's date,
 *    today − retention)` through yesterday. Today is never stored. The copy-only floor (set when a corrupt settings
 *    file was replaced) blocks copying but deletes nothing.
 * 5. **Each day is examined once.** Days inside the copied range are not read again, so a second run the same day
 *    changes nothing. A day is written with [UsageHistoryRepository.replaceDay], so a day written by an interrupted
 *    run is replaced, never duplicated. After a time-zone change days are still keyed by date, so no date is copied
 *    twice or skipped; the hours around the change may overlap or be missing (RISK-039).
 * 6. **Earliest available day:** a block of days that does not directly follow the copied range (the first run, or
 *    days opened up by a longer retention) may begin where Android's records begin, and Android's first day can be
 *    incomplete (probe P8). In such a block the first day with per-app data is stored only if it is the block's
 *    first day and Android also has per-app data for the day before it; otherwise it is skipped as possibly
 *    incomplete. Earlier days of the block are skipped too (at most whole-device totals, outside Android's per-app
 *    window).
 * 7. Days without any data are not stored, but count as examined.
 * 8. **Lengthening retention** (for example 30 → 365 days) examines the newly opened days once: purged days come
 *    back only if Android still has them, they are after the cutoff, and rule 6 accepts them.
 */
class SyncUsageHistoryUseCase @Inject constructor(
    private val records: AppUsageRepository,
    private val history: UsageHistoryRepository,
    private val settings: HistorySettingsRepository,
    private val purge: PurgeExpiredHistoryUseCase,
    private val clock: Clock,
    private val writeLock: HistoryWriteLock = HistoryWriteLock(),
) {
    suspend operator fun invoke(): HistorySyncResult = writeLock.withLock {
        val firstKept = purge()
        if (records.usageAccess() == UsageAccess.GRANTED) copy(firstKept) else HistorySyncResult.NotGranted
    }

    private suspend fun copy(firstKept: LocalDate): HistorySyncResult {
        val zone = clock.zone()
        val yesterday = clock.today().minusDays(1)
        val current = settings.current()
        // The purge applied retention and the history-start cutoff; the copy-only floor (after a corrupt settings
        // file) blocks copying too, without deleting anything.
        val afterFloor = current.copyFloor?.let { it.atZone(zone).toLocalDate().plusDays(1) }
        val windowStart = if (afterFloor == null) firstKept else maxOf(firstKept, afterFloor)

        val stored = mutableListOf<LocalDate>()
        val skipped = mutableListOf<LocalDate>()
        for (block in blocks(windowStart, yesterday, current.copied)) {
            copyBlock(block, zone, stored, skipped)?.let { return it }
            settings.update { it.copy(copied = it.copied.merge(block.first, block.last)) }
        }
        return HistorySyncResult.Done(stored, skipped)
    }

    /** The days still to examine, oldest first. A block is trusted when it directly follows the copied range. */
    private fun blocks(windowStart: LocalDate, yesterday: LocalDate, copied: CopiedRange?): List<Block> = when {
        windowStart.isAfter(yesterday) -> emptyList()

        copied == null || copied.through.isBefore(windowStart.minusDays(1)) ->
            listOf(Block(windowStart, yesterday, trusted = false))

        else -> listOf(
            Block(windowStart, copied.from.minusDays(1), trusted = false),
            Block(maxOf(copied.through.plusDays(1), windowStart), yesterday, trusted = true),
        ).filter { !it.first.isAfter(it.last) }
    }

    /** Copies one block; returns a result only if the copy must stop. */
    private suspend fun copyBlock(
        block: Block,
        zone: ZoneId,
        stored: MutableList<LocalDate>,
        skipped: MutableList<LocalDate>,
    ): HistorySyncResult? {
        var trusted = block.trusted
        var stop: HistorySyncResult? = null
        for (day in block.first.through(block.last)) {
            when (val examined = examine(day, block, trusted, zone)) {
                is Examined.Stop -> {
                    stop = stopped(examined.error, stored)
                    break
                }

                is Examined.Store -> {
                    trusted = true
                    if (examined.record.hasData) {
                        history.replaceDay(examined.record)
                        stored += day
                    }
                }

                Examined.SkipEarliest -> {
                    trusted = true
                    skipped += day
                }

                Examined.BeforeAndroidRecords -> Unit
            }
        }
        return stop
    }

    private suspend fun examine(day: LocalDate, block: Block, trusted: Boolean, zone: ZoneId): Examined =
        when (val read = read(day, zone)) {
            is DomainResult.Failure -> Examined.Stop(read.error)
            is DomainResult.Success -> classify(day, read.value, block, trusted, zone)
        }

    /** Rule 6: in a block that does not follow the copied range, Android's first per-app day may be incomplete. */
    private suspend fun classify(day: LocalDate, record: DayRecord, block: Block, trusted: Boolean, zone: ZoneId) =
        when {
            trusted -> Examined.Store(record)

            record.apps.isEmpty() -> Examined.BeforeAndroidRecords

            day != block.first -> Examined.SkipEarliest

            else -> when (val previous = read(day.minusDays(1), zone)) {
                is DomainResult.Failure -> Examined.Stop(previous.error)

                is DomainResult.Success ->
                    if (previous.value.apps.isNotEmpty()) Examined.Store(record) else Examined.SkipEarliest
            }
        }

    private fun stopped(error: DomainError, stored: List<LocalDate>): HistorySyncResult =
        if (error == DomainError.AccessNotGranted) {
            HistorySyncResult.NotGranted
        } else {
            HistorySyncResult.Interrupted(stored)
        }

    /** Android's records for one local day, as a [DayRecord] (rows without bytes left out). */
    private suspend fun read(day: LocalDate, zone: ZoneId): DomainResult<DayRecord> {
        val interval = day.interval(zone)
        val usage = when (val result = records.uidUsage(interval)) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> return result
        }
        val identities = records.identify(usage.map { it.uid }.toSet())
        val apps = usage.groupBy { (identities[it.uid] ?: AppIdentity.NotVisible).toAppKey() to it.network }
            .map { (key, rows) -> appRow(day, key.first, key.second, rows) }
            .filter { it.total.totalBytes > 0 }
        val device = when (val result = records.deviceUsage(interval)) {
            is DomainResult.Success -> listOf(
                DailyDeviceUsage(day, UsageNetwork.WIFI, result.value.wifi),
                DailyDeviceUsage(day, UsageNetwork.MOBILE, result.value.mobile),
            ).filter { it.bytes.totalBytes > 0 }

            // Whole-device totals are optional, as on the App usage screen.
            is DomainResult.Failure -> emptyList()
        }
        return DomainResult.Success(DayRecord(day, apps, device))
    }

    private fun appRow(day: LocalDate, app: AppKey, network: UsageNetwork, rows: List<UidUsage>) = DailyAppUsage(
        day = day,
        app = app,
        network = network,
        foreground = rows.filter { it.state == UsageState.FOREGROUND }.sum(),
        background = rows.filter { it.state == UsageState.BACKGROUND }.sum(),
    )

    private fun List<UidUsage>.sum(): ByteCounts = fold(ByteCounts.ZERO) { total, row -> total + row.bytes }

    /** Extends the copied range by `[first, last]` if they touch; otherwise the block replaces it (never a gap). */
    private fun CopiedRange?.merge(first: LocalDate, last: LocalDate): CopiedRange {
        val touches = this != null && !first.isAfter(through.plusDays(1)) && !last.isBefore(from.minusDays(1))
        return if (this != null && touches) {
            CopiedRange(minOf(from, first), maxOf(through, last))
        } else {
            CopiedRange(first, last)
        }
    }

    private data class Block(val first: LocalDate, val last: LocalDate, val trusted: Boolean)

    /** What examining one day decided. */
    private sealed interface Examined {
        data class Store(val record: DayRecord) : Examined

        data object SkipEarliest : Examined

        /** No per-app data yet in an untrusted block: before Android's per-app records begin. */
        data object BeforeAndroidRecords : Examined

        data class Stop(val error: DomainError) : Examined
    }
}
