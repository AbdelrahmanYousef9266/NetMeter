package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Deletes history older than the retention period, and history on or before the history-start cutoff
 * (FR-TRAFFIC-007, FR-APP-005, NFR-PRIVACY-008, OD-014, OD-037). Runs every time NetMeter is opened, whether or not
 * Usage Access is on, and right after the period is shortened; never in the background (OD-034).
 *
 * Logic: the first kept day is the later of `today − retention days` (today in the current zone) and the day after
 * the cutoff's date. Every stored day before it is deleted, and the copied range is moved to start there, so that
 * lengthening retention later lets the copy look at those days again (they come back only if Android still has
 * them, see [SyncUsageHistoryUseCase]).
 *
 * Crash safety of delete all: [DeleteAllDataUseCase] writes the cutoff before it deletes the history, so if it is
 * interrupted between the two, this purge removes the remaining days on the next open.
 *
 * @return the first kept day; the history copy never goes earlier.
 */
class PurgeExpiredHistoryUseCase @Inject constructor(
    private val history: UsageHistoryRepository,
    private val settings: HistorySettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): LocalDate {
        val current = settings.current()
        val retentionStart = clock.today().minusDays(current.retention.days)
        val afterCutoff = current.historyStart?.let { it.atZone(clock.zone()).toLocalDate().plusDays(1) }
        val firstKept = if (afterCutoff == null) retentionStart else maxOf(retentionStart, afterCutoff)
        history.deleteBefore(firstKept)
        settings.update { it.copy(copied = it.copied?.startingFrom(firstKept)) }
        return firstKept
    }

    private fun CopiedRange.startingFrom(firstKept: LocalDate): CopiedRange? = when {
        through.isBefore(firstKept) -> null
        from.isBefore(firstKept) -> copy(from = firstKept)
        else -> this
    }
}
