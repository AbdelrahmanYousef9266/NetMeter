package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.usage.AppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.NetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.RawPackage
import com.teckflame.netmeter.core.data.source.usage.RawUsageBucket
import com.teckflame.netmeter.core.data.source.usage.UsageAccessDataSource
import com.teckflame.netmeter.core.data.source.usage.UsageMappers
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** FR-TRAFFIC-003..005, -009: queries, error mapping, and identification, without Android. */
class DefaultAppUsageRepositoryTest {
    private val interval = TimeInterval(Instant.ofEpochMilli(1_000), Instant.ofEpochMilli(9_000))

    private class FakeNetworkStats(private val failure: Throwable? = null) : NetworkStatsDataSource {
        val queries = mutableListOf<Triple<Int, Long, Long>>()
        var byType: Map<Int, List<RawUsageBucket>> = emptyMap()
        var deviceByType: Map<Int, RawUsageBucket?> = emptyMap()

        override fun querySummary(networkType: Int, startMillis: Long, endMillis: Long): List<RawUsageBucket> {
            failure?.let { throw it }
            queries += Triple(networkType, startMillis, endMillis)
            return byType[networkType].orEmpty()
        }

        override fun querySummaryForDevice(networkType: Int, startMillis: Long, endMillis: Long): RawUsageBucket? {
            failure?.let { throw it }
            return deviceByType[networkType]
        }
    }

    private class FakeAccess(private val mode: Int, private val permission: Boolean = false) : UsageAccessDataSource {
        override fun appOpMode() = mode

        override fun permissionGranted() = permission
    }

    private class FakeIdentity(private val packages: Map<Int, List<RawPackage>>) : AppIdentityDataSource {
        val lookedUp = mutableListOf<Int>()

        override fun packagesForUid(uid: Int): List<RawPackage> {
            lookedUp += uid
            return packages[uid].orEmpty()
        }
    }

    private fun TestScope.repository(
        stats: NetworkStatsDataSource = FakeNetworkStats(),
        access: UsageAccessDataSource = FakeAccess(UsageMappers.MODE_ALLOWED),
        identity: AppIdentityDataSource = FakeIdentity(emptyMap()),
    ) = DefaultAppUsageRepository(stats, access, identity, StandardTestDispatcher(testScheduler))

    @Test
    fun wifiAndMobileAreBothQueriedForTheInterval() = runTest {
        val stats = FakeNetworkStats().apply {
            byType = mapOf(
                UsageMappers.TYPE_WIFI to listOf(RawUsageBucket(10_100, UsageMappers.STATE_FOREGROUND, 1_000, 10)),
                UsageMappers.TYPE_MOBILE to listOf(RawUsageBucket(10_100, 1, 20, 2)),
            )
        }

        val result = repository(stats = stats).uidUsage(interval) as DomainResult.Success

        assertEquals(
            listOf(Triple(UsageMappers.TYPE_WIFI, 1_000L, 9_000L), Triple(UsageMappers.TYPE_MOBILE, 1_000L, 9_000L)),
            stats.queries,
        )
        assertEquals(listOf(UsageNetwork.WIFI, UsageNetwork.MOBILE), result.value.map { it.network })
    }

    @Test
    fun securityExceptionMeansAccessNotGranted() = runTest {
        val repository = repository(stats = FakeNetworkStats(failure = SecurityException("no Usage Access")))

        assertEquals(DomainResult.Failure(DomainError.AccessNotGranted), repository.uidUsage(interval))
        assertEquals(DomainResult.Failure(DomainError.AccessNotGranted), repository.deviceUsage(interval))
    }

    @Test
    fun otherPlatformErrorsAreDataUnavailable() = runTest {
        val repository = repository(stats = FakeNetworkStats(failure = IllegalStateException("service died")))

        assertEquals(DomainResult.Failure(DomainError.DataUnavailable), repository.uidUsage(interval))
    }

    @Test
    fun deviceUsageMissingForANetworkIsZero() = runTest {
        val stats = FakeNetworkStats().apply {
            deviceByType = mapOf(UsageMappers.TYPE_WIFI to RawUsageBucket(-1, -1, 5_000, 500))
        }

        val result = repository(stats = stats).deviceUsage(interval)

        assertEquals(DomainResult.Success(DeviceUsage(ByteCounts(5_000, 500), ByteCounts.ZERO)), result)
    }

    @Test
    fun usageAccessFromTheAppOpMode() = runTest {
        assertEquals(UsageAccess.GRANTED, repository(access = FakeAccess(UsageMappers.MODE_ALLOWED)).usageAccess())
        assertEquals(UsageAccess.NOT_GRANTED, repository(access = FakeAccess(IGNORED)).usageAccess())
        assertEquals(
            UsageAccess.GRANTED,
            repository(access = FakeAccess(UsageMappers.MODE_DEFAULT, permission = true)).usageAccess(),
        )
    }

    @Test
    fun specialUidsAreIdentifiedWithoutAPackageLookup() = runTest {
        val identity = FakeIdentity(mapOf(10_100 to listOf(RawPackage("com.example.maps", "Maps"))))

        val result = repository(identity = identity).identify(setOf(-4, -5, 1_000, 10_100, 10_200))

        assertEquals(
            mapOf(
                -4 to AppIdentity.RemovedApp,
                -5 to AppIdentity.Tethering,
                1_000 to AppIdentity.SystemComponent,
                10_100 to AppIdentity.App("com.example.maps", "Maps"),
                10_200 to AppIdentity.NotVisible,
            ),
            result,
        )
        assertEquals("Only app UIDs are looked up", listOf(10_100, 10_200), identity.lookedUp)
    }

    private companion object {
        const val IGNORED = 1
    }
}
