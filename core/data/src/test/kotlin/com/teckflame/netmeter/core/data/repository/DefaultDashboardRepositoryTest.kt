package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.StaticProductAreaSource
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TC-V01-002 (V0.2: TC-V02-008, V0.3: TC-V03-008, V0.7: TC-V07-013): each area's availability; since V0.7 every area
 * is Available.
 */
class DefaultDashboardRepositoryTest {
    private val testScope = TestScope()
    private val repository = DefaultDashboardRepository(
        staticProductAreaSource = StaticProductAreaSource(),
        ioDispatcher = StandardTestDispatcher(testScope.testScheduler),
    )

    @Test
    fun everyProductAreaIsPlannedWithRoadmapTargetVersion() = testScope.runTest {
        val areas = (repository.observeProductAreas().toList().single() as DomainResult.Success).value

        val expected = mapOf(
            ProductAreaId.NETWORK to Availability.Available,
            ProductAreaId.TRAFFIC to Availability.Available,
            ProductAreaId.APP_SECURITY to Availability.Available,
            ProductAreaId.NETWORK_SECURITY to Availability.Available,
            ProductAreaId.PRIVACY_MONITOR to Availability.Available,
            ProductAreaId.SECURITY_ALERTS to Availability.Available,
        )
        assertEquals(expected, areas.associate { it.id to it.availability })
    }

    @Test
    fun containsEachProductAreaExactlyOnce() = testScope.runTest {
        val areas = (repository.observeProductAreas().toList().single() as DomainResult.Success).value

        assertEquals(ProductAreaId.entries.size, areas.size)
        assertEquals(ProductAreaId.entries.toSet(), areas.map { it.id }.toSet())
    }

    /** V0.7 step 11: Security Alerts is available too, so every area is (in its dashboard order). */
    @Test
    fun everyAreaIsAvailableInV07() = testScope.runTest {
        val areas = (repository.observeProductAreas().toList().single() as DomainResult.Success).value

        assertEquals(
            listOf(
                ProductAreaId.NETWORK,
                ProductAreaId.TRAFFIC,
                ProductAreaId.APP_SECURITY,
                ProductAreaId.NETWORK_SECURITY,
                ProductAreaId.PRIVACY_MONITOR,
                ProductAreaId.SECURITY_ALERTS,
            ),
            areas.filter { it.availability == Availability.Available }.map { it.id },
        )
    }
}
