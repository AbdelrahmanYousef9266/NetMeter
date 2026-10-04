package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.repository.FakeDashboardRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** TC-V01-001: the use case returns all six product areas in the defined order. */
class GetDashboardModulesUseCaseTest {
    private val repository = FakeDashboardRepository()
    private val useCase = GetDashboardModulesUseCase(repository)

    @Test
    fun returnsAllSixProductAreasInDisplayOrder() = runTest {
        val unordered = ProductAreaId.entries.reversed().map { area(it) }
        repository.emit(DomainResult.Success(unordered))

        val result = useCase().first()

        val expectedOrder = listOf(
            ProductAreaId.NETWORK,
            ProductAreaId.TRAFFIC,
            ProductAreaId.APP_SECURITY,
            ProductAreaId.NETWORK_SECURITY,
            ProductAreaId.PRIVACY_MONITOR,
            ProductAreaId.SECURITY_ALERTS,
        )
        assertEquals(expectedOrder, (result as DomainResult.Success).value.map { it.id })
    }

    @Test
    fun keepsAvailabilityOfEachArea() = runTest {
        val areas = listOf(area(ProductAreaId.TRAFFIC, minor = 3), area(ProductAreaId.NETWORK, minor = 2))
        repository.emit(DomainResult.Success(areas))

        val result = useCase().first() as DomainResult.Success

        assertEquals(
            listOf(
                Availability.Planned(ReleaseVersion(0, 2)),
                Availability.Planned(ReleaseVersion(0, 3)),
            ),
            result.value.map { it.availability },
        )
    }

    @Test
    fun passesFailureThroughUnchanged() = runTest {
        repository.emit(DomainResult.Failure(DomainError.DataUnavailable))

        val result = useCase().first()

        assertEquals(DomainResult.Failure(DomainError.DataUnavailable), result)
    }

    private fun area(id: ProductAreaId, minor: Int = 1) =
        ProductArea(id, Availability.Planned(ReleaseVersion(0, minor)))
}
