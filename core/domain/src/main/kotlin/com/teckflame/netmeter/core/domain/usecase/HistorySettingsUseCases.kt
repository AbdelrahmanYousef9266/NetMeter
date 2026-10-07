package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.time.Clock
import javax.inject.Inject

/**
 * Changes the retention period (FR-TRAFFIC-007, OD-014). A shorter period deletes older days at once (the screen
 * asks first); a longer one deletes nothing and lets the next copy look at the newly opened days
 * ([SyncUsageHistoryUseCase], rule 8).
 */
class SetRetentionUseCase @Inject constructor(
    private val settings: HistorySettingsRepository,
    private val purge: PurgeExpiredHistoryUseCase,
) {
    suspend operator fun invoke(retention: RetentionPeriod) {
        settings.update { it.copy(retention = retention) }
        purge()
    }
}

/**
 * Deletes all NetMeter data (FR-APP-005, PRIV-CTRL-005, OD-037): every stored history row, then every setting.
 * The settings are replaced in one write by defaults plus a history-start cutoff of now, so the cutoff survives
 * the reset and the next copy never brings back a day on or before today ([SyncUsageHistoryUseCase], rule 4).
 * Android keeps its own records, which NetMeter cannot delete.
 */
class DeleteAllDataUseCase @Inject constructor(
    private val history: UsageHistoryRepository,
    private val settings: HistorySettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        history.deleteAll()
        val now = clock.now()
        settings.update { HistorySettings(historyStart = now) }
    }
}
