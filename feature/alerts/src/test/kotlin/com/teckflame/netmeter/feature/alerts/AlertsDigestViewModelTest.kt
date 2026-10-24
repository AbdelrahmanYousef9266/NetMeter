package com.teckflame.netmeter.feature.alerts

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkSecurityUseCase
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.baseline.BaselineTestData
import com.teckflame.netmeter.core.testing.repository.FakeAlertsVisitRepository
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * V0.9 step 8 (TC-V09-010 Security Alerts; OD-096, owner decisions: the visit is written on open with the previous
 * value kept for this visit; no last visit recorded counts nothing): the "New" labels, the visit, the learning line,
 * and B-01's "Reset what NetLucid learned" from the alert detail.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertsDigestViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val clock = FakeClock(now = Instant.parse("2026-10-14T12:00:00Z"), zone = ZoneId.of("UTC"))
    private val installed = FakeInstalledAppsRepository(listOf(app(packageName = UNUSUAL), app(packageName = NEW)))
    private val baseline = BaselineTestData(unusual = setOf(UNUSUAL), learning = setOf(NEW))
    private val marks = FakeFindingMarkRepository()
    private val settings = FakeHistorySettingsRepository()
    private val visits = FakeAlertsVisitRepository(settings)
    private val appScanSession by lazy {
        AppScanSession(
            ScanAppsUseCase(
                installed,
                marks,
                clock,
                TestFindingRules.app,
                TestFindingRules.correlation,
                FakeBackgroundHistorySource(),
                baseline = baseline.scanBaseline(clock),
            ),
            UpdateFindingMarksUseCase(marks, clock),
            clock,
            mainDispatcherRule.testDispatcher,
        )
    }
    private val networkSession by lazy {
        val observe = ObserveNetworkSecurityUseCase(FakeNetworkSecuritySource(), clock, TestFindingRules.network)
        NetworkSecuritySession(observe)
    }
    private val alertSession by lazy { AlertSession(appScanSession, networkSession) }
    private val display = object : AlertsDisplaySource {
        override suspend fun label(packageName: String) = "Name of $packageName"
    }

    private val checksCard = ChecksCardUseCase(FakeUiHintsRepository())

    private fun list(state: SavedStateHandle = SavedStateHandle()) =
        AlertsViewModel(state, alertSession, appScanSession, networkSession, display, visits, clock, checksCard)

    private fun TestScope.open(viewModel: AlertsViewModel): AlertsContent.Result {
        backgroundScope.launch { viewModel.uiState.collect {} }
        viewModel.onVisible()
        advanceUntilIdle()
        viewModel.onHidden()
        return viewModel.uiState.value.content as AlertsContent.Result
    }

    private fun b01Id(): String = appScanSession.latest.value!!.apps.single { it.app.packageName == UNUSUAL }
        .findings.single { it.ruleId == "B-01" }.id

    @Test
    fun theFirstVisitShowsNothingNewAndRecordsTheVisit() = runTest(mainDispatcherRule.testDispatcher) {
        val content = open(list())

        assertEquals("no last visit recorded: nothing is new", emptySet<String>(), content.newIds)
        assertEquals("the visit is recorded", clock.now, visits.lastVisit())
    }

    @Test
    fun aFindingFirstSeenAfterTheLastVisitIsNewDuringTheVisit() = runTest(mainDispatcherRule.testDispatcher) {
        visits.setLastVisit(clock.now.minusSeconds(DAY))
        val viewModel = list()

        val content = open(viewModel)

        assertEquals(setOf(b01Id()), content.newIds)
        assertEquals("the visit moved on", clock.now, visits.lastVisit())
        val during = (viewModel.uiState.value.content as AlertsContent.Result).newIds
        assertEquals("still new during this visit", setOf(b01Id()), during)

        clock.now = clock.now.plusSeconds(MINUTE)
        val next = open(list())
        assertEquals("the next visit: not new any more", emptySet<String>(), next.newIds)
    }

    @Test
    fun theLabelsSurviveRecreationWithinTheVisit() = runTest(mainDispatcherRule.testDispatcher) {
        visits.setLastVisit(clock.now.minusSeconds(DAY))
        val state = SavedStateHandle()
        open(list(state))

        val restored = list(SavedStateHandle(state.keys().associateWith { state.get<Any>(it) }))
        backgroundScope.launch { restored.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(setOf(b01Id()), (restored.uiState.value.content as AlertsContent.Result).newIds)
    }

    @Test
    fun theLearningLineCountsTheLearningApps() = runTest(mainDispatcherRule.testDispatcher) {
        val content = open(list())
        assertEquals(1, content.learningStatus?.count)

        val viewModel = list()
        viewModel.onAreaFilter(AreaFilter.NETWORK)
        val network = open(viewModel)
        assertEquals("not with the Network filter", null, network.learningStatus)
    }

    @Test
    fun resetFromTheAlertDetailAsksMovesTheAnchorAndScansAgain() = runTest(mainDispatcherRule.testDispatcher) {
        appScanSession.scan()
        val id = b01Id()
        val detail = AlertDetailViewModel(
            SavedStateHandle(mapOf("findingId" to id)),
            alertSession,
            appScanSession,
            networkSession,
            display,
            ResetBaselineUseCase(baseline.anchors, clock),
        )
        backgroundScope.launch { detail.uiState.collect {} }
        backgroundScope.launch { detail.confirmingBaselineReset.collect {} }
        detail.onBaselineResetRequested()
        advanceUntilIdle()
        assertTrue(detail.confirmingBaselineReset.value)

        detail.onBaselineResetConfirmed()
        advanceUntilIdle()

        assertEquals(false, detail.confirmingBaselineReset.value)
        assertEquals(AnchorReason.RESET, baseline.anchors.current.single { it.packageName == UNUSUAL }.reason)
        assertEquals(null, (detail.uiState.value as AlertDetailContent.Result).alert)
    }

    private companion object {
        const val UNUSUAL = "test.alerts.unusual"
        const val NEW = "test.alerts.new"
        const val DAY = 86_400L
        const val MINUTE = 60L
    }
}
