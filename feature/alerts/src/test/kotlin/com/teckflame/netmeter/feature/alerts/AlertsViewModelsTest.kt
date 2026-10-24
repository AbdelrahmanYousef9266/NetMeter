package com.teckflame.netmeter.feature.alerts

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.AlertArea
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkSecurityUseCase
import com.teckflame.netmeter.core.domain.usecase.ResetBaselineUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeAlertsVisitRepository
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeBaselineAnchorRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import java.io.IOException
import com.teckflame.netmeter.core.findingui.R as FindingR

/**
 * TC-V07-011, -012, -014 (logic; FR-ALERT-001..003 as amended, OD-071..OD-073): the sections in order with
 * "For your information" collapsed; the area and classification filters; the expanded sections and filters kept in
 * saved state (process death); marks and Undo; the correlation status; the empty state; and the checks running only
 * while the screen is visible (OD-072).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val monitor = app(
        packageName = "test.app.monitor",
        installer = fromFile,
        specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
    )
    private val debug = app(packageName = "test.app.debug", installer = fromFile, debuggable = true)
    private val installed = FakeInstalledAppsRepository(listOf(monitor, debug))
    private val marks = FakeFindingMarkRepository()
    private val clock = FakeClock()
    private val network = FakeNetworkSecuritySource()
    private val appScanSession by lazy {
        AppScanSession(
            ScanAppsUseCase(
                installed,
                marks,
                clock,
                TestFindingRules.app,
                TestFindingRules.correlation,
                FakeBackgroundHistorySource(),
            ),
            UpdateFindingMarksUseCase(marks, clock),
            clock,
            mainDispatcherRule.testDispatcher,
        )
    }
    private val networkSession by lazy {
        NetworkSecuritySession(ObserveNetworkSecurityUseCase(network, clock, TestFindingRules.network))
    }
    private val alertSession by lazy { AlertSession(appScanSession, networkSession) }
    private val display = object : AlertsDisplaySource {
        override suspend fun label(packageName: String) = "Name of $packageName"
    }
    private var savedState = SavedStateHandle()
    private val visits = FakeAlertsVisitRepository()
    private val checksCard = ChecksCardUseCase(FakeUiHintsRepository())
    private val list by lazy {
        AlertsViewModel(savedState, alertSession, appScanSession, networkSession, display, visits, clock, checksCard)
    }

    private val anchors = FakeBaselineAnchorRepository()

    private fun detail(findingId: String) = AlertDetailViewModel(
        SavedStateHandle(mapOf("findingId" to findingId)),
        alertSession,
        appScanSession,
        networkSession,
        display,
        ResetBaselineUseCase(anchors, clock),
    )

    private fun TestScope.collect(vararg flows: Flow<*>) {
        flows.forEach { flow -> backgroundScope.launch { flow.collect {} } }
        runCurrent()
    }

    private fun TestScope.visibleWithOpenWifi() {
        collect(list.uiState)
        network.send(NetworkSecurityTestData.openWifi)
        list.onVisible()
        runCurrent()
    }

    private val result get() = list.uiState.value.content as AlertsContent.Result

    @Test
    fun sectionsInOrderWithForYourInformationCollapsed() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()

        assertEquals(
            listOf(AlertSection.REVIEW_RECOMMENDED, AlertSection.FOR_YOUR_INFORMATION),
            result.sections.map { it.section },
        )
        assertEquals(listOf(true, false), result.sections.map { it.expanded })
        assertEquals(listOf("R-01"), result.sections.first().alerts.map { it.finding.ruleId })
        assertEquals(setOf("R-08", "NS-01"), result.sections[1].alerts.map { it.finding.ruleId }.toSet())
    }

    @Test
    fun areaAndClassificationFilters() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()

        list.onAreaFilter(AreaFilter.NETWORK)
        runCurrent()
        assertEquals(setOf(AlertArea.NETWORK), result.sections.flatMap { it.alerts }.map { it.area }.toSet())
        assertNull("the correlation status belongs to the apps", result.correlationStatus)

        list.onAreaFilter(AreaFilter.APPS)
        list.onClassificationFilter(ClassificationFilter.REVIEW_RECOMMENDED)
        runCurrent()
        assertEquals(listOf("R-01"), result.sections.flatMap { it.alerts }.map { it.finding.ruleId })

        list.onAreaFilter(AreaFilter.NETWORK)
        runCurrent()
        assertTrue("nothing matches", result.sections.isEmpty())
        assertTrue("but the checks found something", result.anyAlert)
    }

    @Test
    fun filtersAndSectionsSurviveProcessDeath() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()
        list.onAreaFilter(AreaFilter.APPS)
        list.onClassificationFilter(ClassificationFilter.FOR_YOUR_INFORMATION)
        list.onToggleSection(AlertSection.FOR_YOUR_INFORMATION)
        list.onToggleLimits()
        runCurrent()

        // A new ViewModel on the restored saved state, as after process death.
        val restored = AlertsViewModel(
            SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }),
            alertSession,
            appScanSession,
            networkSession,
            display,
            visits,
            clock,
            checksCard,
        )
        collect(restored.uiState)
        val state = restored.uiState.value
        assertEquals(AreaFilter.APPS, state.area)
        assertEquals(ClassificationFilter.FOR_YOUR_INFORMATION, state.classification)
        assertFalse(state.limitsExpanded)
        val sections = (state.content as AlertsContent.Result).sections
        assertEquals(listOf(AlertSection.FOR_YOUR_INFORMATION to true), sections.map { it.section to it.expanded })
    }

    @Test
    fun markingAndUndoMoveTheAlertBetweenSections() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()
        val r08 = result.sections[1].alerts.single { it.finding.ruleId == "R-08" }
        val detail = detail(r08.finding.id)
        collect(detail.uiState)

        detail.onMark(MarkStatus.DISMISSED)
        runCurrent()
        val dismissed = result.sections.single { it.section == AlertSection.DISMISSED }
        assertEquals(listOf(r08.finding.id), dismissed.alerts.map { it.finding.id })
        assertEquals(1, marks.current.size)

        detail.onUndo()
        runCurrent()
        assertTrue(result.sections.none { it.section == AlertSection.DISMISSED })
        assertTrue(marks.current.isEmpty())
    }

    @Test
    fun aNetworkAlertCannotBeMarked() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()
        val ns01 = result.sections.flatMap { it.alerts }.single { it is Alert.NetworkAlert }
        val detail = detail(ns01.finding.id)
        collect(detail.uiState)

        detail.onMark(MarkStatus.REVIEWED)
        runCurrent()

        assertTrue("nothing stored for a network", marks.current.isEmpty())
        val shown = (detail.uiState.value as AlertDetailContent.Result).alert
        assertTrue(shown is Alert.NetworkAlert)
    }

    @Test
    fun theCorrelationStatusIsStated() = runTest(mainDispatcherRule.testDispatcher) {
        visibleWithOpenWifi()
        assertEquals(UiText(FindingR.string.core_findingui_status_no_usage_access), result.correlationStatus)
    }

    @Test
    fun emptyStateWhenTheChecksFoundNothing() = runTest(mainDispatcherRule.testDispatcher) {
        installed.apps = listOf(app(packageName = "test.app.plain"))
        collect(list.uiState)
        network.send(NetworkSecurityTestData.homeWifi)
        list.onVisible()
        runCurrent()

        assertTrue(result.sections.isEmpty())
        assertFalse(result.anyAlert)
        assertTrue(result.networkChecked)
    }

    @Test
    fun checksRunOnlyWhileVisible() = runTest(mainDispatcherRule.testDispatcher) {
        collect(list.uiState)
        assertEquals(AlertsContent.Loading, list.uiState.value.content)
        assertEquals(0, installed.scans)
        assertEquals(0, network.subscribers.value)

        list.onVisible()
        runCurrent()
        assertEquals(1, installed.scans)
        assertEquals(1, network.subscribers.value)

        list.onHidden()
        runCurrent()
        assertEquals("the network check stops with the screen", 0, network.subscribers.value)
    }

    @Test
    fun aFailedScanWithNoEarlierResultIsAnError() = runTest(mainDispatcherRule.testDispatcher) {
        installed.failNextRead = IOException("binder")
        collect(list.uiState)
        list.onVisible()
        runCurrent()
        assertEquals(AlertsContent.Error, list.uiState.value.content)
    }

    /** V0.7 step 11c: an incomplete scan reaches the screen as its count (then the screen never says "No findings"). */
    @Test
    fun aPartialScanIsCountedOnScreen() = runTest(mainDispatcherRule.testDispatcher) {
        installed.apps = listOf(app(packageName = "test.app.plain"))
        installed.listedWithoutInfo = setOf("test.app.updating")
        collect(list.uiState)
        network.send(NetworkSecurityTestData.homeWifi)
        list.onVisible()
        runCurrent()

        assertEquals(1, result.incompleteApps)
        assertTrue(result.sections.isEmpty())
        assertFalse(result.anyAlert)
    }

    @Test
    fun aNetworkCheckAloneStaysLoadingUntilTheAppsAreChecked() {
        val snapshot = NetworkSecurityTestData.openWifi
        val networkOnly = SecurityAlerts.of(
            null,
            NetworkSecurityCheck(snapshot, TestFindingRules.network.evaluate(snapshot, scanTime)),
        )
        fun content(progress: CheckProgress) =
            alertsContent(networkOnly, progress, AreaFilter.ALL, ClassificationFilter.ALL, DefaultExpandedSections)

        assertEquals("never the empty state before the apps", AlertsContent.Loading, content(CheckProgress(true)))
        assertEquals(AlertsContent.Error, content(CheckProgress(checking = false, failed = true)))
    }
}
