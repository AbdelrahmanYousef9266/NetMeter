package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.baseline.BaselineTestData
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import com.teckflame.netmeter.feature.appsecurity.navigation.AppDetailDestination
import com.teckflame.netmeter.feature.appsecurity.navigation.FindingDetailDestination
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * V0.9 step 8 (TC-V09-010 App Security; FR-PRIVACY-006, FR-BASELINE-002, -004; RISK-068): B-01 in the list and the
 * detail, the learning apps in their own section and never under "No findings", and "Reset what NetLucid learned"
 * from the app detail and from B-01's detail (cancel, confirm, a new scan, kept through recreation).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BaselineViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val clock = FakeClock(now = Instant.parse("2026-10-14T12:00:00Z"), zone = ZoneId.of("UTC"))
    private val installed = FakeInstalledAppsRepository(
        listOf(
            app(packageName = UNUSUAL),
            app(packageName = STEADY),
            app(packageName = LEARNING),
            app(packageName = PREINSTALLED, preinstalled = true),
        ),
    )
    private val baseline = BaselineTestData(
        unusual = setOf(UNUSUAL),
        steady = setOf(STEADY, PREINSTALLED),
        learning = setOf(LEARNING),
    )
    private val marks = FakeFindingMarkRepository()
    private val reset = ResetBaselineUseCase(baseline.anchors, clock)
    private val session by lazy {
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

    private fun appDetail(packageName: String, state: Map<String, Any> = emptyMap()) = AppDetailViewModel(
        SavedStateHandle(mapOf(AppDetailDestination.PACKAGE_NAME to packageName) + state),
        session,
        FakeAppDisplaySource(),
        reset,
    )

    private fun TestScope.scanned(viewModel: AppScanViewModel) {
        viewModel.onVisible()
        advanceUntilIdle()
    }

    @Test
    fun learningAppsHaveTheirOwnSectionAndB01IsForYourInformation() = runTest(mainDispatcherRule.testDispatcher) {
        session.scan()
        val sections = session.latest.value!!.toSections()

        assertEquals(listOf(LEARNING), sections.learning.map { it.packageName })
        assertFalse("never under No findings (RISK-068)", sections.noFindings.any { it.packageName == LEARNING })
        assertEquals(setOf(STEADY, PREINSTALLED), sections.noFindings.map { it.packageName }.toSet())
        val info = sections.forYourInformation.single()
        assertEquals(UNUSUAL, info.packageName)
        assertEquals("B-01", info.top?.ruleId)
        assertEquals(listOf(UserAction.APP_INFO, UserAction.RESET_BASELINE), info.top?.explanation?.recommendedActions)
    }

    @Test
    fun theAppDetailSaysLearningAndOffersResetOnlyWithABaseline() = runTest(mainDispatcherRule.testDispatcher) {
        session.scan()
        val scan = session.latest.value!!

        val learning = scan.detailOf(LEARNING)!!
        assertTrue(learning.learning)
        assertTrue(learning.hasBaseline)
        assertFalse(scan.detailOf(STEADY)!!.learning)
        assertTrue(scan.detailOf(STEADY)!!.hasBaseline)
        assertFalse("pre-installed: out of B-01's scope, no reset", scan.detailOf(PREINSTALLED)!!.hasBaseline)
    }

    @Test
    fun resetFromTheAppDetailAsksMovesTheAnchorAndScansAgain() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = appDetail(UNUSUAL)
        backgroundScope.launch { viewModel.uiState.collect {} }
        scanned(viewModel)
        val scansBefore = installed.scans

        viewModel.onBaselineResetRequested()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.confirmingBaselineReset)
        viewModel.onBaselineResetCancelled()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.confirmingBaselineReset)
        val unchanged = baseline.anchors.current.single { it.packageName == UNUSUAL }
        assertEquals("cancel changes nothing", AnchorReason.FIRST, unchanged.reason)

        viewModel.onBaselineResetRequested()
        viewModel.onBaselineResetConfirmed()
        advanceUntilIdle()

        val anchor = baseline.anchors.current.single { it.packageName == UNUSUAL }
        assertEquals(AnchorReason.RESET, anchor.reason)
        assertEquals(LocalDate.of(2026, 10, 14), anchor.day)
        assertEquals("a new scan right away", scansBefore + 1, installed.scans)
        val detail = (viewModel.uiState.value.content as ScanContent.Result).value!!
        assertTrue("learning again", detail.learning)
        assertTrue("B-01 gone after the complete scan", detail.findings.none { it.ruleId == "B-01" })
    }

    @Test
    fun resetFromB01sDetailAsksFirstAndTheDialogSurvivesRecreation() = runTest(mainDispatcherRule.testDispatcher) {
        session.scan()
        val b01 = session.latest.value!!.apps.single { it.app.packageName == UNUSUAL }.findings.single()
        val state = SavedStateHandle(
            mapOf(FindingDetailDestination.PACKAGE_NAME to UNUSUAL, FindingDetailDestination.FINDING_ID to b01.id),
        )
        val viewModel = FindingDetailViewModel(state, session, FakeAppDisplaySource(), reset)
        backgroundScope.launch { viewModel.uiState.collect {} }
        viewModel.onBaselineResetRequested()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.confirmingBaselineReset)

        val restored = FindingDetailViewModel(
            SavedStateHandle(state.keys().associateWith { state.get<Any>(it) }),
            session,
            FakeAppDisplaySource(),
            reset,
        )
        backgroundScope.launch { restored.uiState.collect {} }
        advanceUntilIdle()
        assertTrue("recreation keeps the dialog", restored.uiState.value.confirmingBaselineReset)

        restored.onBaselineResetConfirmed()
        advanceUntilIdle()
        assertFalse(restored.uiState.value.confirmingBaselineReset)
        val after = (restored.uiState.value.content as ScanContent.Result).value
        assertNull("the finding is gone after the new scan", after)
        assertEquals(setOf(UNUSUAL, LEARNING), session.latest.value!!.baseline!!.learningPackages)
    }

    @Test
    fun theAppDetailResetDialogSurvivesRecreation() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = appDetail(STEADY, mapOf("confirmingBaselineReset" to true))
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.confirmingBaselineReset)
    }

    private companion object {
        const val UNUSUAL = "test.base.unusual"
        const val STEADY = "test.base.steady"
        const val LEARNING = "test.base.learning"
        const val PREINSTALLED = "test.base.preinstalled"
    }
}
