package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-TRAFFIC-005: one Usage Access check; a failure counts as not granted. */
class CheckUsageAccessUseCaseTest {
    private val repository = FakeAppUsageRepository()
    private val useCase = CheckUsageAccessUseCase(repository)

    @Test
    fun reportsTheRepositoryAnswer() = runTest {
        repository.access = UsageAccess.GRANTED
        assertEquals(UsageAccess.GRANTED, useCase())

        repository.access = UsageAccess.NOT_GRANTED
        assertEquals(UsageAccess.NOT_GRANTED, useCase())
    }

    @Test
    fun failedCheckIsNotGranted() = runTest {
        repository.access = UsageAccess.GRANTED
        repository.accessFailure = SecurityException("app op service unavailable")

        assertEquals(UsageAccess.NOT_GRANTED, useCase())
    }
}
