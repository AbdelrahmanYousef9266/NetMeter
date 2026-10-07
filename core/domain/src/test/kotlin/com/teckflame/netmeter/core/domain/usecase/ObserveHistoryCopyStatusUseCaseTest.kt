package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** FR-TRAFFIC-010, OD-039: the copy runs with Usage Access; without it, it has stopped and says since when. */
class ObserveHistoryCopyStatusUseCaseTest {
    private val records = FakeAppUsageRepository()
    private val settings = FakeHistorySettingsRepository(
        HistorySettings(copied = CopiedRange(LocalDate.of(2026, 7, 9), LocalDate.of(2026, 10, 6))),
    )
    private val useCase = ObserveHistoryCopyStatusUseCase(settings, ObserveUsageAccessUseCase(records))

    @Test
    fun copyingWithUsageAccess() = runTest {
        assertEquals(HistoryCopyStatus.Copying, useCase(flowOf(Unit)).first())
    }

    @Test
    fun stoppedSinceTheDayAfterTheLastCopiedDay() = runTest {
        records.access = UsageAccess.NOT_GRANTED

        assertEquals(HistoryCopyStatus.Stopped(LocalDate.of(2026, 10, 7)), useCase(flowOf(Unit)).first())
    }

    @Test
    fun stoppedWithoutADateWhenNothingWasCopied() = runTest {
        records.access = UsageAccess.NOT_GRANTED
        settings.update { HistorySettings() }

        assertEquals(HistoryCopyStatus.Stopped(null), useCase(flowOf(Unit)).first())
    }
}
