package com.teckflame.netmeter.core.data.source.network

import com.teckflame.netmeter.core.data.source.network.SilentSourceGuard.Companion.MAX_SETTLE_CHECKS
import com.teckflame.netmeter.core.data.source.network.SilentSourceGuard.Companion.REGISTRATION_SETTLE_MILLIS
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * RISK-032: after registering its callback, a network source reports "none" if it is still silent and there really is
 * no matching network, checking up to three times, one second apart. Virtual time.
 */
class SilentSourceGuardTest {
    private val sent = mutableListOf<Pair<Long, String?>>()
    private var networkPresent = false
    private var checks = 0

    private fun TestScope.guard() = SilentSourceGuard<String?> { sent += testScheduler.currentTime to it }

    private fun TestScope.settle(guard: SilentSourceGuard<String?>) = launch {
        guard.settle(none = null) {
            checks++
            !networkPresent
        }
    }

    @Test
    fun silentWithoutNetworkReportsNoneAfterOneSecond() = runTest {
        val guard = guard()
        settle(guard)

        advanceTimeBy(REGISTRATION_SETTLE_MILLIS - 1)
        assertEquals(emptyList<Pair<Long, String?>>(), sent)
        advanceTimeBy(1)
        runCurrent()

        assertEquals(listOf(REGISTRATION_SETTLE_MILLIS to null), sent)
        assertEquals(1, checks)
    }

    @Test
    fun networkStillPresentAtOneSecondAndGoneAtTwoReportsNoneAtTwoSeconds() = runTest {
        val guard = guard()
        networkPresent = true // still being torn down
        settle(guard)

        advanceTimeBy(REGISTRATION_SETTLE_MILLIS)
        runCurrent()
        assertEquals(emptyList<Pair<Long, String?>>(), sent)

        networkPresent = false
        advanceTimeBy(REGISTRATION_SETTLE_MILLIS)
        runCurrent()

        assertEquals(listOf(2 * REGISTRATION_SETTLE_MILLIS to null), sent)
        assertEquals(2, checks)
    }

    @Test
    fun callbackValueStopsTheChecks() = runTest {
        val guard = guard()
        settle(guard)

        advanceTimeBy(REGISTRATION_SETTLE_MILLIS / 2)
        guard.send("wifi") // callback
        advanceTimeBy(MAX_SETTLE_CHECKS * REGISTRATION_SETTLE_MILLIS)
        runCurrent()

        assertEquals(listOf(REGISTRATION_SETTLE_MILLIS / 2 to "wifi"), sent)
        assertEquals(0, checks)
    }

    @Test
    fun upFrontNoneMeansNoChecks() = runTest {
        val guard = guard()
        guard.send(null) // up-front "none"
        settle(guard)

        advanceTimeBy(MAX_SETTLE_CHECKS * REGISTRATION_SETTLE_MILLIS)
        runCurrent()

        assertEquals(listOf(0L to null), sent)
        assertEquals(0, checks)
    }

    @Test
    fun networkPresentThroughoutNeverReportsNone() = runTest {
        val guard = guard()
        networkPresent = true
        settle(guard)

        advanceTimeBy(10 * REGISTRATION_SETTLE_MILLIS)
        runCurrent()

        assertEquals(emptyList<Pair<Long, String?>>(), sent)
        assertEquals(MAX_SETTLE_CHECKS, checks)
    }

    @Test
    fun cancellationStopsTheChecks() = runTest {
        val guard = guard()
        networkPresent = true
        val job = settle(guard)

        advanceTimeBy(REGISTRATION_SETTLE_MILLIS)
        runCurrent()
        job.cancel() // last collector left: the callbackFlow is closed
        networkPresent = false
        advanceTimeBy(10 * REGISTRATION_SETTLE_MILLIS)
        runCurrent()

        assertEquals(emptyList<Pair<Long, String?>>(), sent)
        assertEquals(1, checks)
    }
}
