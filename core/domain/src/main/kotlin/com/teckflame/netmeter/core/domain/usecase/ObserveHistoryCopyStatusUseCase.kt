package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/**
 * Whether the history copy runs, for the Usage history screen (FR-TRAFFIC-010, OD-039).
 *
 * Logic: Usage Access is checked each time [visible] emits ([ObserveUsageAccessUseCase]). With access the copy runs
 * at app open. Without it the copy has stopped; the first day not copied is the day after the copied range, or
 * unknown if nothing was ever copied. Stored days stay either way.
 */
class ObserveHistoryCopyStatusUseCase @Inject constructor(
    private val settings: HistorySettingsRepository,
    private val observeUsageAccess: ObserveUsageAccessUseCase,
) {
    operator fun invoke(visible: Flow<Unit>): Flow<HistoryCopyStatus> =
        combine(observeUsageAccess(visible), settings.settings()) { access, current ->
            when (access) {
                UsageAccess.GRANTED -> HistoryCopyStatus.Copying
                UsageAccess.NOT_GRANTED -> HistoryCopyStatus.Stopped(current.copied?.through?.plusDays(1))
            }
        }.distinctUntilChanged()
}
