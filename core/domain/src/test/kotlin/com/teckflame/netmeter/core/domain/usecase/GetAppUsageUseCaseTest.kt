package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageRow
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/** TC-V03-003 (FR-TRAFFIC-003, -004, -005, -009): per-app usage is merged, labelled, and sorted. */
class GetAppUsageUseCaseTest {
    private val repository = FakeAppUsageRepository()
    private val clock = FakeClock(now = Instant.parse("2026-10-06T16:30:00Z"), zone = ZoneId.of("America/New_York"))
    private val useCase = GetAppUsageUseCase(repository, clock)

    private val browser = AppIdentity.App("com.example.browser", "Browser")
    private val maps = AppIdentity.App("com.example.maps", "Maps")

    private fun usage(uid: Int, network: UsageNetwork, state: UsageState, down: Long, up: Long = 0) =
        UidUsage(uid, network, state, ByteCounts(down, up))

    private suspend fun report(range: UsageRange = UsageRange.TODAY) = useCase(range) as AppUsageResult.Report

    @Test
    fun withoutUsageAccessNothingIsQueried() = runTest {
        repository.access = UsageAccess.NOT_GRANTED

        assertEquals(AppUsageResult.NotGranted, useCase(UsageRange.TODAY))
        assertEquals(0, repository.queries)
    }

    @Test
    fun accessRevokedBeforeTheQueryIsNotGranted() = runTest {
        repository.uidUsage = DomainResult.Failure(DomainError.AccessNotGranted)

        assertEquals(AppUsageResult.NotGranted, useCase(UsageRange.TODAY))
    }

    @Test
    fun androidErrorIsUnavailable() = runTest {
        repository.uidUsage = DomainResult.Failure(DomainError.DataUnavailable)

        assertEquals(AppUsageResult.Unavailable, useCase(UsageRange.TODAY))
    }

    @Test
    fun rangeIsResolvedWithTheClockAndTimeZone() = runTest {
        report(UsageRange.TODAY)
        report(UsageRange.LAST_24_HOURS)

        assertEquals(
            listOf(
                TimeInterval(Instant.parse("2026-10-06T04:00:00Z"), clock.now),
                TimeInterval(Instant.parse("2026-10-05T16:30:00Z"), clock.now),
            ),
            repository.queriedIntervals,
        )
    }

    @Test
    fun recordsAreMergedPerAppByNetworkAndState() = runTest {
        repository.identities = mapOf(10_100 to browser)
        repository.uidUsage = DomainResult.Success(
            listOf(
                usage(10_100, UsageNetwork.WIFI, UsageState.FOREGROUND, down = 1_000, up = 100),
                usage(10_100, UsageNetwork.WIFI, UsageState.BACKGROUND, down = 200, up = 20),
                usage(10_100, UsageNetwork.MOBILE, UsageState.FOREGROUND, down = 30, up = 3),
                usage(10_100, UsageNetwork.MOBILE, UsageState.BACKGROUND, down = 4),
            ),
        )

        val row = report().rows.single()

        assertEquals(browser, row.identity)
        assertEquals(
            UsageSplit(
                wifiForeground = ByteCounts(1_000, 100),
                wifiBackground = ByteCounts(200, 20),
                mobileForeground = ByteCounts(30, 3),
                mobileBackground = ByteCounts(4, 0),
            ),
            row.usage,
        )
        assertEquals(ByteCounts(1_200, 120), row.usage.wifi)
        assertEquals(ByteCounts(204, 20), row.usage.background)
        assertEquals(1, row.uidCount)
    }

    @Test
    fun categoriesAreCombinedIntoOneRowEach() = runTest {
        repository.identities = mapOf(
            1_000 to AppIdentity.SystemComponent,
            1_010 to AppIdentity.SystemComponent,
            10_200 to AppIdentity.NotVisible,
            10_201 to AppIdentity.NotVisible,
            -4 to AppIdentity.RemovedApp,
            -5 to AppIdentity.Tethering,
        )
        repository.uidUsage = DomainResult.Success(
            listOf(1_000, 1_010, 10_200, 10_201, -4, -5).map {
                usage(it, UsageNetwork.WIFI, UsageState.BACKGROUND, 10)
            },
        )

        val rows = report().rows.associateBy { it.identity }

        assertEquals(4, rows.size)
        assertEquals(2, rows.getValue(AppIdentity.SystemComponent).uidCount)
        assertEquals(ByteCounts(20, 0), rows.getValue(AppIdentity.NotVisible).usage.total)
        assertEquals(1, rows.getValue(AppIdentity.RemovedApp).uidCount)
        assertEquals(1, rows.getValue(AppIdentity.Tethering).uidCount)
    }

    @Test
    fun unidentifiedUidIsAnOtherApp() = runTest {
        repository.uidUsage = DomainResult.Success(listOf(usage(10_300, UsageNetwork.WIFI, UsageState.FOREGROUND, 5)))

        assertEquals(AppIdentity.NotVisible, report().rows.single().identity)
    }

    @Test
    fun rowsAreSortedByTotalThenNameAndEmptyRowsAreLeftOut() = runTest {
        repository.identities = mapOf(1 to maps, 2 to browser, 3 to AppIdentity.App("com.example.idle", "Idle"))
        repository.uidUsage = DomainResult.Success(
            listOf(
                usage(1, UsageNetwork.WIFI, UsageState.FOREGROUND, down = 500),
                usage(2, UsageNetwork.MOBILE, UsageState.FOREGROUND, down = 400, up = 100),
                usage(3, UsageNetwork.WIFI, UsageState.FOREGROUND, down = 0),
                usage(4, UsageNetwork.WIFI, UsageState.FOREGROUND, down = 9_000),
            ),
        )

        val identities = report().rows.map(AppUsageRow::identity)

        // 4 (not visible) 9 000; then Browser and Maps, both 500, by name; Idle has no usage.
        assertEquals(listOf(AppIdentity.NotVisible, browser, maps), identities)
    }

    @Test
    fun deviceUsageIsShownWhenAvailable() = runTest {
        val device = DeviceUsage(wifi = ByteCounts(5_000, 500), mobile = ByteCounts(700, 70))
        repository.deviceUsage = DomainResult.Success(device)

        assertEquals(Fact.Known(device), report().device)
    }

    @Test
    fun rowsAreStillShownWithoutDeviceUsage() = runTest {
        repository.identities = mapOf(1 to maps)
        repository.uidUsage = DomainResult.Success(listOf(usage(1, UsageNetwork.WIFI, UsageState.FOREGROUND, 10)))
        repository.deviceUsage = DomainResult.Failure(DomainError.DataUnavailable)

        val report = report()

        assertEquals(Fact.Unavailable(UnavailableReason.NotProvided), report.device)
        assertEquals(1, report.rows.size)
    }
}
