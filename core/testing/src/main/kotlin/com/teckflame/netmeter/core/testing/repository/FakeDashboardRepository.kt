package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Test double for [DashboardRepository]. Emits nothing until a test calls [emit],
 * so tests can observe loading states before data arrives.
 */
class FakeDashboardRepository : DashboardRepository {
    private val results = MutableSharedFlow<DomainResult<List<ProductArea>>>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    override fun observeProductAreas(): Flow<DomainResult<List<ProductArea>>> = results

    /** Sends [result] to current and future collectors. */
    fun emit(result: DomainResult<List<ProductArea>>) {
        results.tryEmit(result)
    }

    /** Forgets the last emitted result, so new collectors wait for the next [emit]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun reset() {
        results.resetReplayCache()
    }
}
