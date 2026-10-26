package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * TC-V05-012, -016, -021 (UI logic; UI-SCR-030, OD-047, RISK-050): nothing is scanned until the screen is visible;
 * a scan shows "Checking your apps…" and then the sections; the last result stays on screen while a new scan runs
 * and after a failed one; leaving the screen cancels the scan; the card, the sections, and the reset dialog survive
 * process death; "Reset" removes every mark.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppSecurityListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val installed = GatedInstalledApps(listOf(reviewApp, infoApp, plainApp))
    private val marks = FakeFindingMarkRepository()
    private var savedState = SavedStateHandle()
    private val session by lazy { testSession(installed, marks, mainDispatcherRule.testDispatcher) }
    private val uiHints = FakeUiHintsRepository()
    private val viewModel by lazy {
        AppSecurityListViewModel(savedState, session, FakeAppDisplaySource(), ChecksCardUseCase(uiHints))
    }

    private fun TestScope.collect() = backgroundScope.launch { viewModel.uiState.collect {} }.also { runCurrent() }

    private fun TestScope.scanOnce() {
        viewModel.onVisible()
        runCurrent()
        installed.release()
        runCurrent()
    }

    private val content get() = viewModel.uiState.value.content

    @Test
    fun nothingIsScannedUntilTheScreenIsVisible() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        advanceTimeBy(60_000)

        assertEquals(0, installed.reads)
        assertEquals(ScanContent.Loading, content)
    }

    @Test
    fun aScanShowsLoadingThenTheSections() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        viewModel.onVisible()
        runCurrent()
        assertEquals(ScanContent.Loading, content)

        installed.release()
        runCurrent()

        val result = content as ScanContent.Result
        assertEquals(ScanProgress(), result.progress)
        assertEquals(listOf(reviewApp.packageName), result.value.reviewRecommended.map { it.packageName })
        assertEquals(listOf(infoApp.packageName), result.value.forYourInformation.map { it.packageName })
        assertEquals(listOf(plainApp.packageName), result.value.noFindings.map { it.packageName })
    }

    @Test
    fun theLastResultStaysWhileANewScanRunsAndAfterItFails() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        scanOnce()

        viewModel.onCheckAgain()
        runCurrent()
        val checking = content as ScanContent.Result
        assertTrue(checking.progress.checking)
        assertEquals(1, checking.value.reviewRecommended.size)

        installed.release(succeed = false)
        runCurrent()
        val failed = content as ScanContent.Result
        assertEquals(ScanProgress(checking = false, failed = true), failed.progress)
        assertEquals(1, failed.value.reviewRecommended.size)
    }

    @Test
    fun aFailedFirstScanShowsTheErrorAndTryAgainScans() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        viewModel.onVisible()
        runCurrent()
        installed.release(succeed = false)
        runCurrent()
        assertEquals(ScanContent.Error, content)

        viewModel.onCheckAgain()
        runCurrent()
        assertEquals(ScanContent.Loading, content)
        installed.release()
        runCurrent()
        assertTrue(content is ScanContent.Result)
        assertEquals(2, installed.reads)
    }

    @Test
    fun leavingTheScreenCancelsTheScan() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        viewModel.onVisible()
        runCurrent()

        viewModel.onHidden()
        runCurrent()
        installed.release()
        runCurrent()

        assertEquals("Cancelled: no result, no error", ScanContent.Loading, content)
        assertEquals(null, session.latest.value)
        advanceTimeBy(60_000)
        assertEquals("Nothing scans again while hidden", 1, installed.reads)
    }

    @Test
    fun visibleAgainWhileScanningStartsNoSecondScan() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        viewModel.onVisible()
        runCurrent()
        viewModel.onVisible()
        runCurrent()

        assertEquals(1, installed.reads)
    }

    @Test
    fun cardSectionsAndDialogAreKeptInSavedState() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        assertTrue("The card starts expanded", viewModel.uiState.value.limitsExpanded)

        viewModel.onToggleLimits()
        viewModel.onToggleSection(CollapsibleSection.REVIEWED)
        viewModel.onToggleSection(CollapsibleSection.NO_FINDINGS)
        viewModel.onToggleSection(CollapsibleSection.NO_FINDINGS)
        viewModel.onResetRequested()
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.limitsExpanded)
        assertEquals(setOf(CollapsibleSection.REVIEWED), state.expanded)
        assertTrue(state.confirmingReset)
        assertEquals(false, savedState.get<Boolean>("limitsExpanded"))
        assertEquals(arrayListOf("REVIEWED"), savedState.get<ArrayList<String>>("expandedSections"))
    }

    @Test
    fun stateIsRestoredAfterProcessDeath() = runTest(mainDispatcherRule.testDispatcher) {
        savedState = SavedStateHandle(
            mapOf(
                "limitsExpanded" to false,
                "expandedSections" to arrayListOf("DISMISSED", "NO_FINDINGS"),
                "confirmingReset" to true,
            ),
        )
        collect()

        val state = viewModel.uiState.value
        assertFalse(state.limitsExpanded)
        assertEquals(setOf(CollapsibleSection.DISMISSED, CollapsibleSection.NO_FINDINGS), state.expanded)
        assertTrue(state.confirmingReset)
    }

    @Test
    fun resetRemovesEveryMarkAfterTheDialog() = runTest(mainDispatcherRule.testDispatcher) {
        collect()
        scanOnce()
        val scanned = session.latest.value!!.apps.first { it.app.packageName == infoApp.packageName }
        session.update(MarkChange.Mark(scanned, scanned.findings.single(), MarkStatus.DISMISSED))
        runCurrent()
        assertEquals(1, (content as ScanContent.Result).value.dismissed.size)

        viewModel.onResetRequested()
        viewModel.onResetCancelled()
        runCurrent()
        assertFalse(viewModel.uiState.value.confirmingReset)
        assertEquals(1, marks.current.size)

        viewModel.onResetRequested()
        viewModel.onResetConfirmed()
        runCurrent()

        assertFalse(viewModel.uiState.value.confirmingReset)
        assertTrue(marks.current.isEmpty())
        val sections = (content as ScanContent.Result).value
        assertTrue(sections.dismissed.isEmpty())
        assertEquals(FindingStatus.ACTIVE, sections.forYourInformation.single().top!!.status)
    }

    @Test
    fun displayLookupsAreDelegated() = runTest(mainDispatcherRule.testDispatcher) {
        assertEquals("Name of a", viewModel.label("a"))
        assertEquals("1.0", viewModel.version("a"))
        assertEquals(null, viewModel.icon("a", 40))
    }
}
