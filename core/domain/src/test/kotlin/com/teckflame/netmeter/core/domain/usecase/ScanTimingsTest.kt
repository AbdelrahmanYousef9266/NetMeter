package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * V0.7 step 11f: the scan's parts are consecutive laps, so they add up to its total exactly (the phone checks rely
 * on it), and every part is measured.
 */
class ScanTimingsTest {
    /** Elapsed real time that moves 1 ms at every read. */
    private val ticking = object : Clock {
        private var elapsed = 1_000L

        override fun elapsedRealtimeMillis(): Long = elapsed++

        override fun now(): Instant = Instant.parse("2026-10-13T12:00:00Z")

        override fun zone(): ZoneId = ZoneId.of("UTC")
    }

    @Test
    fun thePartsAddUpToTheTotal() = runTest {
        val scan = ScanAppsUseCase(
            FakeInstalledAppsRepository(listOf(app(packageName = "test.app.debug", debuggable = true))),
            FakeFindingMarkRepository(),
            ticking,
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )()

        val timings = requireNotNull((scan as DomainResult.Success).value.timings)
        assertEquals(timings.totalMs, timings.partsMs)
        assertTrue("every part is a lap of at least 1 ms here", timings.totalMs >= PARTS)
    }

    private companion object {
        const val PARTS = 12L
    }
}
