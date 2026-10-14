package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Fix 1 of the V0.9 Plan (§2): the days the history copy examined (the history settings' `CopiedRange`) and the first
 * stored day, which together say which days are covered. A failed read covers nothing ([CoveredRange.NOTHING]), so
 * B-01 then counts every day as missing and stays silent; this port never throws except for cancellation.
 */
internal class DefaultCoveredRangeSource @Inject constructor(
    private val settings: HistorySettingsRepository,
    private val history: UsageHistoryRepository,
) : CoveredRangeSource {
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // a failed read covers nothing; nothing is logged
    override suspend fun coveredRange(): CoveredRange = try {
        val copied = settings.current().copied
        CoveredRange(
            copiedFrom = copied?.from?.toEpochDay(),
            copiedThrough = copied?.through?.toEpochDay(),
            firstStoredDay = history.firstStoredDay().first()?.toEpochDay(),
        )
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        CoveredRange.NOTHING
    }
}
