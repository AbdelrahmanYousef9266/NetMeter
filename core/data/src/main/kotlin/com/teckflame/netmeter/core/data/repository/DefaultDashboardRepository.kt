package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.StaticProductAreaSource
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** [DashboardRepository] backed by [StaticProductAreaSource]. Reads on the injected I/O dispatcher. */
class DefaultDashboardRepository @Inject constructor(
    private val staticProductAreaSource: StaticProductAreaSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : DashboardRepository {
    override fun observeProductAreas(): Flow<DomainResult<List<ProductArea>>> =
        flow { emit(DomainResult.Success(staticProductAreaSource.productAreas())) }
            .flowOn(ioDispatcher)
}
