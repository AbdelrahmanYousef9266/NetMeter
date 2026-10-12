package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
import com.teckflame.netmeter.core.domain.rules.RuleOutcome
import com.teckflame.netmeter.core.domain.rules.RuleRejection
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V06-002, -003 (FR-NETSEC-001, -002, -004; V0.6 Plan §6, OD-059): findings follow each new snapshot, unchanged
 * snapshots are not re-evaluated, and the source is read only while the result is collected (TC-V03-011).
 */
class ObserveNetworkSecurityUseCaseTest {
    private val source = FakeNetworkSecuritySource()
    private val clock = FakeClock()
    private val useCase = ObserveNetworkSecurityUseCase(source, clock, TestFindingRules.network)

    @Test
    fun findingsFollowTheSnapshot() = runTest {
        source.send(NetworkSecurityTestData.openWifi)
        val check = useCase().first()
        assertEquals(NetworkSecurityTestData.openWifi, check.snapshot)
        assertEquals(listOf("NS-01"), check.findings.map { it.ruleId })
        assertEquals(clock.now, check.findings.single().firstSeen)
    }

    @Test
    fun updatesWhileCollectedAndSkipsUnchangedSnapshots() = runTest(UnconfinedTestDispatcher()) {
        val seen = mutableListOf<NetworkSecurityCheck>()
        val job = launch { useCase().toList(seen) }
        source.send(NetworkSecurityTestData.signInWifi)
        source.send(NetworkSecurityTestData.signInWifi)
        source.send(NetworkSecurityTestData.signInWifi.copy(captivePortal = false, validated = true))
        source.send(NetworkSecurityTestData.mobileData)
        job.cancel()

        assertEquals(
            listOf(listOf("NS-01", "NS-03"), listOf("NS-01"), emptyList()),
            seen.map { check -> check.findings.map { it.ruleId } },
        )
    }

    @Test
    fun readsTheSourceOnlyWhileCollected() = runTest(UnconfinedTestDispatcher()) {
        val flow = useCase()
        assertEquals("nothing runs until the screen collects", 0, source.subscribers.value)
        val job = launch { flow.collect {} }
        assertEquals(1, source.subscribers.value)
        job.cancel()
        assertEquals("nothing outlives the collection", 0, source.subscribers.value)
    }

    /** V0.7 step 8: a rejection fails fast in debug builds and is dropped in release builds. */
    @Test
    fun aRejectionFailsFastOrIsDropped() = runTest {
        source.send(NetworkSecurityTestData.openWifi)
        val rejecting = NetworkFindingRules { _, _ ->
            RuleOutcome(emptyList(), listOf(RuleRejection("NS-99", "ABOVE_CEILING:HIGH_RISK")))
        }

        val failing = runCatching {
            ObserveNetworkSecurityUseCase(source, clock, rejecting, RejectionPolicy.FailFast)().first()
        }.exceptionOrNull()
        val dropped = ObserveNetworkSecurityUseCase(source, clock, rejecting, RejectionPolicy.Drop)().first()

        assertTrue(failing is IllegalStateException)
        assertEquals(emptyList<String>(), dropped.findings.map { it.ruleId })
    }
}
