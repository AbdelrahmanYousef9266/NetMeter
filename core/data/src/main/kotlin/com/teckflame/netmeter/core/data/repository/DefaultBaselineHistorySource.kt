package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.usecase.CheckUsageAccessUseCase
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * The history port of B-01 (V0.9 Plan §2, RISK-070), read on demand while a screen is visible; nothing is cached,
 * scheduled, or logged. Not called by the scan before V0.9 step 7.
 *
 * - Usage Access is checked first ([CheckUsageAccessUseCase]: a failed check counts as not granted). Without it the
 *   answer is [BaselineHistory.NoUsageAccess], even if days are stored.
 * - Then the window's per-app daily sums (**one** grouped query, summed over networks, package rows only) and each
 *   app's first stored day, reduced by [BaselineHistory.Days.of]. A failed read is [BaselineHistory.Unreadable]; this
 *   port never throws except for cancellation.
 */
internal class DefaultBaselineHistorySource @Inject constructor(
    private val usage: AppUsageRepository,
    private val history: UsageHistoryRepository,
) : BaselineHistorySource {
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // a failed read is a status; nothing is logged
    override suspend fun read(window: BaselineWindow): BaselineHistory {
        if (CheckUsageAccessUseCase(usage)() != UsageAccess.GRANTED) return BaselineHistory.NoUsageAccess
        return try {
            val rows = history.backgroundSentPerDay(window.from, window.toExclusive)
            BaselineHistory.Days.of(window, rows, history.firstStoredDayPerApp(window.toExclusive))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            BaselineHistory.Unreadable
        }
    }
}
