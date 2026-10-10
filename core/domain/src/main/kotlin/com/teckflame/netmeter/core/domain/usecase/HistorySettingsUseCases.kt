package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** The retention period, and every change (UI-SCR-023, FR-APP-004). */
class ObserveRetentionUseCase @Inject constructor(private val settings: HistorySettingsRepository) {
    operator fun invoke(): Flow<RetentionPeriod> = settings.settings().map { it.retention }.distinctUntilChanged()
}

/**
 * Changes the retention period (FR-TRAFFIC-007, OD-014). A shorter period deletes older days at once (the screen
 * asks first); a longer one deletes nothing and lets the next copy look at the newly opened days
 * ([SyncUsageHistoryUseCase], rule 8).
 */
class SetRetentionUseCase @Inject constructor(
    private val settings: HistorySettingsRepository,
    private val purge: PurgeExpiredHistoryUseCase,
    private val writeLock: HistoryWriteLock = HistoryWriteLock(),
) {
    suspend operator fun invoke(retention: RetentionPeriod) = writeLock.withLock {
        settings.update { it.copy(retention = retention) }
        purge()
    }
}

/**
 * Deletes all NetMeter data (FR-APP-005, PRIV-CTRL-005, OD-037). Android keeps its own records, which NetMeter
 * cannot delete.
 *
 * Order, for crash safety (history and settings are separate stores): **first** the settings are replaced, in one
 * write, by defaults plus a history-start cutoff of now; **then** every finding mark is deleted (V0.5, OD-046,
 * RISK-049); **last** all stored history is deleted, which also erases the deleted rows of both from the database
 * files (`VACUUM`, WAL truncated to 0 bytes; marks and history share the file).
 * - Interrupted before the settings write: nothing has changed; delete all can be retried.
 * - Interrupted after it: the cutoff exists, so the next open deletes every remaining day on or before it
 *   ([PurgeExpiredHistoryUseCase]) and never copies those days back ([SyncUsageHistoryUseCase]). Marks that were not
 *   deleted yet stay until delete all is run again; no mark is ever written by delete all.
 *
 * A copy running at the same time finishes first ([HistoryWriteLock]), so it cannot store old days afterwards.
 *
 * After the files, the process's in-memory app scan is forgotten ([InMemoryScanReset], V0.5 step 12): no result and
 * no marks are left on screen, the dashboard's App Security card says "Check the access your apps have" again, and
 * App Security and Privacy Monitor scan anew when opened.
 */
class DeleteAllDataUseCase @Inject constructor(
    private val history: UsageHistoryRepository,
    private val settings: HistorySettingsRepository,
    private val marks: FindingMarkRepository,
    private val clock: Clock,
    private val writeLock: HistoryWriteLock = HistoryWriteLock(),
    private val scanReset: InMemoryScanReset = InMemoryScanReset.None,
) {
    suspend operator fun invoke() = writeLock.withLock {
        val now = clock.now()
        settings.update { HistorySettings(historyStart = now) }
        marks.removeAll()
        history.deleteAll()
        scanReset.reset()
    }
}
