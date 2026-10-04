package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.flow.Flow

/** Source of the dashboard's product areas. Implemented in `:core:data`. */
interface DashboardRepository {
    fun observeProductAreas(): Flow<DomainResult<List<ProductArea>>>
}
