package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource
import com.teckflame.netmeter.core.domain.usecase.CheckUsageAccessUseCase
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * The history port of the correlation rules (V0.7 Plan §3.3, §8; RISK-060), read once per app scan while a screen is
 * visible; nothing is cached, scheduled, or logged.
 *
 * - Usage Access is checked first ([CheckUsageAccessUseCase]: a failed check counts as not granted). Without it the
 *   answer is [BackgroundHistory.NoUsageAccess], even if days are stored (plan §3.4).
 * - Then **one** query of the stored per-app rows of the whole window, for all apps (the existing history DAO), reduced
 *   by [BackgroundHistory.Days.of]. A failed read is [BackgroundHistory.Unreadable]; this port never throws except
 *   for cancellation.
 */
internal class DefaultBackgroundHistorySource @Inject constructor(
    private val usage: AppUsageRepository,
    private val history: UsageHistoryRepository,
) : BackgroundHistorySource {
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // a failed read is a status; nothing is logged
    override suspend fun read(window: CorrelationWindow): BackgroundHistory {
        if (CheckUsageAccessUseCase(usage)() != UsageAccess.GRANTED) return BackgroundHistory.NoUsageAccess
        return try {
            BackgroundHistory.Days.of(window, history.appUsage(window.from, window.toExclusive))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            BackgroundHistory.Unreadable
        }
    }
}
