package com.teckflame.netmeter.feature.appsecurity

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeBaselineAnchorRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import com.teckflame.netmeter.feature.appsecurity.navigation.AppDetailDestination
import com.teckflame.netmeter.feature.appsecurity.navigation.FindingDetailDestination
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V05-009 (UI part), -012, -021 (UI-SCR-030 app detail, UI-SCR-031): the app and the finding come from the route
 * arguments kept in [SavedStateHandle] (so they survive process death); the detail screens scan while visible;
 * "Mark as reviewed", "Dismiss", and "Undo" store the mark and show it at once with its day; an app or finding the
 * scan no longer has is shown as such.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppSecurityDetailViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val installed = GatedInstalledApps(listOf(reviewApp, infoApp))
    private val marks = FakeFindingMarkRepository()
    private val session by lazy { testSession(installed, marks, mainDispatcherRule.testDispatcher) }
    private var appState = SavedStateHandle(mapOf(AppDetailDestination.PACKAGE_NAME to reviewApp.packageName))
    private val anchors = FakeBaselineAnchorRepository()
    private val resetBaseline = ResetBaselineUseCase(anchors, FakeClock())
    private val appDetail by lazy { AppDetailViewModel(appState, session, FakeAppDisplaySource(), resetBaseline) }
    private val findingId by lazy { session.latest.value!!.apps.first().findings.single().id }

    private fun findingViewModel(packageName: String = reviewApp.packageName, id: String = findingId) =
        FindingDetailViewModel(
            SavedStateHandle(
                mapOf(FindingDetailDestination.PACKAGE_NAME to packageName, FindingDetailDestination.FINDING_ID to id),
            ),
            session,
            FakeAppDisplaySource(),
            resetBaseline,
        )

    private fun TestScope.scan(viewModel: AppScanViewModel) {
        viewModel.onVisible()
        runCurrent()
        installed.release()
        runCurrent()
    }

    @Test
    fun appDetailShowsTheRouteAppWithItsFindingsAndAccess() = runTest(mainDispatcherRule.testDispatcher) {
        backgroundScope.launch { appDetail.uiState.collect {} }
        runCurrent()
        assertEquals(ScanContent.Loading, appDetail.uiState.value.content)

        scan(appDetail)

        val detail = (appDetail.uiState.value.content as ScanContent.Result).value!!
        assertEquals(reviewApp.packageName, appDetail.packageName)
        assertEquals(listOf("R-01"), detail.findings.map { it.ruleId })
        assertEquals(2, detail.access.size)
    }

    @Test
    fun appDetailOfAnAppTheScanNoLongerHas() = runTest(mainDispatcherRule.testDispatcher) {
        appState = SavedStateHandle(mapOf(AppDetailDestination.PACKAGE_NAME to "com.example.gone"))
        backgroundScope.launch { appDetail.uiState.collect {} }
        scan(appDetail)

        assertNull((appDetail.uiState.value.content as ScanContent.Result).value)
    }

    @Test
    fun signerExpansionIsKeptAndRestored() = runTest(mainDispatcherRule.testDispatcher) {
        backgroundScope.launch { appDetail.uiState.collect {} }
        runCurrent()
        assertFalse(appDetail.uiState.value.signerExpanded)

        appDetail.onToggleSigner()
        runCurrent()
        assertTrue(appDetail.uiState.value.signerExpanded)

        val restored = AppDetailViewModel(
            SavedStateHandle(mapOf(AppDetailDestination.PACKAGE_NAME to "x", "signerExpanded" to true)),
            session,
            FakeAppDisplaySource(),
            resetBaseline,
        )
        backgroundScope.launch { restored.uiState.collect {} }
        runCurrent()
        assertTrue(restored.uiState.value.signerExpanded)
    }

    @Test
    fun markShowsTheDayAndUndoMakesTheFindingActiveAgain() = runTest(mainDispatcherRule.testDispatcher) {
        scan(appDetail)
        val viewModel = findingViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
        val before = (viewModel.uiState.value.content as ScanContent.Result).value!!
        assertEquals(FindingStatus.ACTIVE, before.finding.status)
        assertNull(before.markedOn)

        viewModel.onMark(MarkStatus.REVIEWED)
        runCurrent()
        val marked = (viewModel.uiState.value.content as ScanContent.Result).value!!
        assertEquals(FindingStatus.REVIEWED, marked.finding.status)
        assertEquals(LocalDate.of(2026, 10, 9), marked.markedOn)
        assertEquals(MarkStatus.REVIEWED, marks.current.getValue(findingId).status)

        viewModel.onUndo()
        runCurrent()
        val undone = (viewModel.uiState.value.content as ScanContent.Result).value!!
        assertEquals(FindingStatus.ACTIVE, undone.finding.status)
        assertNull(undone.markedOn)
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun dismissIsStoredAsDismissed() = runTest(mainDispatcherRule.testDispatcher) {
        scan(appDetail)
        val viewModel = findingViewModel()

        viewModel.onMark(MarkStatus.DISMISSED)
        runCurrent()

        assertEquals(MarkStatus.DISMISSED, marks.current.getValue(findingId).status)
    }

    @Test
    fun aFindingTheScanNoLongerHasCannotBeMarked() = runTest(mainDispatcherRule.testDispatcher) {
        scan(appDetail)
        val viewModel = findingViewModel(id = "0".repeat(64))
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()

        assertNull((viewModel.uiState.value.content as ScanContent.Result).value)
        viewModel.onMark(MarkStatus.REVIEWED)
        runCurrent()
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun theFindingDetailScansWhileVisible() = runTest(mainDispatcherRule.testDispatcher) {
        scan(appDetail)
        val viewModel = findingViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        viewModel.onVisible()
        runCurrent()
        assertTrue((viewModel.uiState.value.content as ScanContent.Result).progress.checking)
        installed.release()
        runCurrent()

        assertEquals(2, installed.reads)
        assertEquals(reviewApp.packageName, viewModel.packageName)
    }
}
