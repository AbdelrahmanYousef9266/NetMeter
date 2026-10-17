package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.time.ScanSections
import com.teckflame.netmeter.core.domain.time.ScanTrace
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/**
 * V0.95 step 4 (OD-105, TC-V095-008): the scan's trace sections are the whole scan and one per lap, in `ScanTimings`'
 * order, each begun once and ended once with its own cookie, with fixed names only; a scan that stops early leaves
 * none open; tracing changes nothing the scan returns.
 */
class ScanTraceTest {
    private class RecordingTrace : ScanTrace {
        val events = mutableListOf<String>()
        private val open = mutableMapOf<Int, String>()
        private var next = 0

        override fun begin(section: String): Int {
            val cookie = ++next
            open[cookie] = section
            events += "begin $section"
            return cookie
        }

        override fun end(section: String, cookie: Int) {
            assertEquals("ended with the cookie of its own begin", section, open.remove(cookie))
            events += "end $section"
        }

        fun stillOpen(): Collection<String> = open.values
    }

    private val clock = FakeClock(now = Instant.parse("2026-10-17T12:00:00Z"))
    private val installed = FakeInstalledAppsRepository(listOf(app(packageName = "test.app.debug", debuggable = true)))

    private fun scan(trace: ScanTrace) = ScanAppsUseCase(
        installed,
        FakeFindingMarkRepository(),
        clock,
        TestFindingRules.app,
        TestFindingRules.correlation,
        FakeBackgroundHistorySource(),
        trace = trace,
    )

    @Test
    fun theScanAndEachLapAreOneSectionInOrder() = runTest {
        val trace = RecordingTrace()
        scan(trace)()

        val expected = listOf("begin ${ScanSections.SCAN}") +
            ScanSections.PARTS.flatMap { listOf("begin $it", "end $it") } +
            "end ${ScanSections.SCAN}"
        assertEquals(expected, trace.events)
        assertTrue(trace.stillOpen().isEmpty())
    }

    @Test
    fun oneSectionPerTimedPart() {
        assertEquals("one section per ScanTimings lap", 12, ScanSections.PARTS.size)
        assertEquals(ScanSections.PARTS.size, ScanSections.PARTS.toSet().size)
        (ScanSections.PARTS + ScanSections.SCAN).forEach {
            assertTrue("fixed, short names only: $it", it.startsWith("NetMeter scan") && it.length <= MAX_NAME)
        }
    }

    @Test
    fun aScanWithoutAnInventoryLeavesNoSectionOpen() = runTest {
        installed.failNextRead = IOException("unreadable package list")
        val trace = RecordingTrace()

        val result = scan(trace)()

        assertTrue(result is DomainResult.Failure)
        assertTrue("every begun section ended: ${trace.stillOpen()}", trace.stillOpen().isEmpty())
        assertEquals("end ${ScanSections.SCAN}", trace.events.last())
    }

    @Test
    fun tracingChangesNothingTheScanReturns() = runTest {
        val traced = (scan(RecordingTrace())() as DomainResult.Success).value
        val untraced = (scan(ScanTrace.None)() as DomainResult.Success).value

        assertEquals(untraced.copy(timings = null), traced.copy(timings = null))
    }

    private companion object {
        /** Android trace section names are limited to 127 characters; these stay far below. */
        const val MAX_NAME = 40
    }
}
