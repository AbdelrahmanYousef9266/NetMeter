package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Deletes history older than the retention period (FR-TRAFFIC-007, NFR-PRIVACY-008, OD-014). Runs when NetMeter is
 * opened and right after the period is shortened; never in the background (OD-034).
 *
 * Logic: the first kept day is `today − retention days` (today in the current zone). Every stored day before it is
 * deleted, and the copied range is moved to start there, so that lengthening retention later lets the copy look at
 * those days again (they come back only if Android still has them, see [SyncUsageHistoryUseCase]).
 *
 * @return the first kept day.
 */
class PurgeExpiredHistoryUseCase @Inject constructor(
    private val history: UsageHistoryRepository,
    private val settings: HistorySettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): LocalDate {
        val firstKept = clock.today().minusDays(settings.current().retention.days)
        history.deleteBefore(firstKept)
        settings.update { current -> current.copy(copied = current.copied?.startingFrom(firstKept)) }
        return firstKept
    }

    private fun CopiedRange.startingFrom(firstKept: LocalDate): CopiedRange? = when {
        through.isBefore(firstKept) -> null
        from.isBefore(firstKept) -> copy(from = firstKept)
        else -> this
    }
}
