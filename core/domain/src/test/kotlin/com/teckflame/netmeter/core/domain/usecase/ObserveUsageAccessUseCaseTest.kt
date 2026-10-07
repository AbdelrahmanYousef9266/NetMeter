package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-TRAFFIC-005, NFR-PERM-003: Usage Access is checked each time the screen becomes visible. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveUsageAccessUseCaseTest {
    private val repository = FakeAppUsageRepository()
    private val useCase = ObserveUsageAccessUseCase(repository)
    private val visible = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    @Test
    fun checkedOnEveryVisibleEventAndOnlyChangesAreEmitted() = runTest {
        val results = mutableListOf<UsageAccess>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { useCase(visible).toList(results) }

        repository.access = UsageAccess.NOT_GRANTED
        visible.emit(Unit)
        visible.emit(Unit) // back from somewhere else, still not granted
        repository.access = UsageAccess.GRANTED // granted in Android's settings
        visible.emit(Unit)
        repository.access = UsageAccess.NOT_GRANTED // revoked while NetMeter was in the background
        visible.emit(Unit)

        assertEquals(listOf(UsageAccess.NOT_GRANTED, UsageAccess.GRANTED, UsageAccess.NOT_GRANTED), results)
        assertEquals(4, repository.accessChecks)
    }

    @Test
    fun failedCheckCountsAsNotGranted() = runTest {
        val results = mutableListOf<UsageAccess>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { useCase(visible).toList(results) }

        repository.accessFailure = SecurityException("app op service unavailable")
        visible.emit(Unit)

        assertEquals(listOf(UsageAccess.NOT_GRANTED), results)
    }
}
