package com.teckflame.netmeter.feature.networksecurity

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkSecurityUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * TC-V06-006, -008, -012 ViewModel part (UI-SCR-050, NFR-BATTERY-001): the network is read only while the screen
 * collects, it follows changes live, the last check reaches the dashboard's session, and the expanded findings and
 * the "What NetLucid checks" card survive recreation through [SavedStateHandle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkSecurityViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val source = FakeNetworkSecuritySource()
    private val uiHints = FakeUiHintsRepository()
    private val session =
        NetworkSecuritySession(ObserveNetworkSecurityUseCase(source, FakeClock(), TestFindingRules.network))

    private fun viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        session: NetworkSecuritySession = this.session,
    ) = NetworkSecurityViewModel(savedState, session, ChecksCardUseCase(uiHints))

    @Test
    fun loadingThenFollowsTheNetworkLive() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(NetworkSecurityContent.Loading, viewModel.uiState.value.content)

        source.send(NetworkSecurityTestData.homeWifi)
        runCurrent()
        val home = viewModel.uiState.value.content as NetworkSecurityContent.Wifi
        assertTrue(home.findings.isEmpty())

        source.send(NetworkSecurityTestData.openWifi)
        runCurrent()
        val open = viewModel.uiState.value.content as NetworkSecurityContent.Wifi
        assertEquals(listOf("NS-01"), open.findings.map { it.ruleId })

        source.send(NetworkSecurityTestData.mobileData)
        runCurrent()
        assertEquals(NetworkSecurityContent.NotOnWifi(noNetwork = false), viewModel.uiState.value.content)
        collector.cancel()
    }

    @Test
    fun theLastCheckReachesTheDashboardSession() = runTest(mainDispatcherRule.testDispatcher) {
        assertNull(session.latest.value)
        val viewModel = viewModel()
        val collector = launch { viewModel.uiState.collect {} }
        source.send(NetworkSecurityTestData.proxyWifi)
        runCurrent()
        assertEquals(listOf("NS-04"), session.latest.value?.findings?.map { it.ruleId })
        collector.cancel()
    }

    @Test
    fun readsOnlyWhileCollectedAndStopsFiveSecondsAfter() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel()
        runCurrent()
        assertEquals("nothing is read before the screen collects", 0, source.subscribers.value)
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(1, source.subscribers.value)

        collector.cancel()
        advanceTimeBy(NetworkSecurityViewModel.STOP_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertEquals("kept across a rotation", 1, source.subscribers.value)
        advanceTimeBy(2)
        runCurrent()
        assertEquals("released after the timeout", 0, source.subscribers.value)
    }

    @Test
    fun errorThenRetry() = runTest(mainDispatcherRule.testDispatcher) {
        val failingOnce = object : NetworkSecuritySource {
            var calls = 0

            override fun snapshots(): Flow<NetworkSecuritySnapshot> = flow {
                calls++
                if (calls == 1) error("no connectivity service")
                emit(NetworkSecurityTestData.homeWifi)
            }
        }
        val failingSession =
            NetworkSecuritySession(ObserveNetworkSecurityUseCase(failingOnce, FakeClock(), TestFindingRules.network))
        val viewModel = viewModel(session = failingSession)
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(NetworkSecurityContent.Error, viewModel.uiState.value.content)

        viewModel.onRetry()
        runCurrent()
        assertTrue(viewModel.uiState.value.content is NetworkSecurityContent.Wifi)
        collector.cancel()
    }

    /**
     * TC-V096-008 (V0.96 UX-06): expanded on the screen's first view only; a later visit (a new ViewModel, no saved
     * state) starts collapsed; once the user opens it, later visits start expanded.
     */
    @Test
    fun theCardIsExpandedOnTheFirstVisitOnlyThenRemembered() = runTest(mainDispatcherRule.testDispatcher) {
        val first = viewModel()
        val one = launch { first.uiState.collect {} }
        runCurrent()
        assertTrue(first.uiState.value.limitsExpanded)
        one.cancel()

        val second = viewModel()
        val two = launch { second.uiState.collect {} }
        runCurrent()
        assertFalse("collapsed after the first view", second.uiState.value.limitsExpanded)
        second.onToggleLimits()
        runCurrent()
        two.cancel()

        val third = viewModel()
        val three = launch { third.uiState.collect {} }
        runCurrent()
        assertTrue("the user's choice is kept", third.uiState.value.limitsExpanded)
        three.cancel()
    }

    @Test
    fun expandedFindingsAndTheCardAreKeptInSavedState() = runTest(mainDispatcherRule.testDispatcher) {
        val savedState = SavedStateHandle()
        val viewModel = viewModel(savedState)
        val collector = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertTrue("the card starts expanded", viewModel.uiState.value.limitsExpanded)

        viewModel.onToggleFinding("NS-03")
        viewModel.onToggleFinding("NS-04")
        viewModel.onToggleFinding("NS-04")
        viewModel.onToggleLimits()
        runCurrent()
        assertEquals(setOf("NS-03"), viewModel.uiState.value.expandedFindings)
        assertFalse(viewModel.uiState.value.limitsExpanded)
        collector.cancel()

        // Recreation or process death: a new ViewModel with the same saved state.
        val restored = viewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        val again = launch { restored.uiState.collect {} }
        runCurrent()
        assertEquals(setOf("NS-03"), restored.uiState.value.expandedFindings)
        assertFalse(restored.uiState.value.limitsExpanded)
        again.cancel()
    }
}
