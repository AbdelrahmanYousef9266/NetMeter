package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Provides the dashboard's product areas in display order (FR-DASH-001).
 *
 * Deliberate V0.1 walking-skeleton exception (ADR-0002): this use case keeps the required
 * UI → ViewModel → use case → repository path. Its only logic is enforcing display order.
 */
class GetDashboardModulesUseCase @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) {
    operator fun invoke(): Flow<DomainResult<List<ProductArea>>> =
        dashboardRepository.observeProductAreas().map { result ->
            when (result) {
                is DomainResult.Success -> DomainResult.Success(result.value.sortedBy { it.id.ordinal })
                is DomainResult.Failure -> result
            }
        }
}
