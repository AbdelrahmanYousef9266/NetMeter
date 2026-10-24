package com.teckflame.netmeter.feature.dashboard

import app.cash.turbine.test
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.network.Transport
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AlertSession
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.domain.usecase.GetDashboardModulesUseCase
import com.teckflame.netmeter.core.domain.usecase.HistoryWriteLock
import com.teckflame.netmeter.core.domain.usecase.MarkChange
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.core.domain.usecase.ObserveLiveTrafficUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkSecurityUseCase
import com.teckflame.netmeter.core.domain.usecase.ObserveNetworkStatusUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.network.NetworkTestData
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.repository.FakeAlertsVisitRepository
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeDashboardRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkRepository
import com.teckflame.netmeter.core.testing.repository.FakeNetworkSecuritySource
import com.teckflame.netmeter.core.testing.repository.FakeTrafficRepository
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import com.teckflame.netmeter.core.testing.traffic.TrafficTestData
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeDashboardRepository()
    private val networkRepository = FakeNetworkRepository()
    private val trafficRepository = FakeTrafficRepository()

    // Built on first use inside the test, after MainDispatcherRule has set Main (see its KDoc).
    private val viewModel by lazy {
        DashboardViewModel(
            GetDashboardModulesUseCase(repository),
            ObserveNetworkStatusUseCase(networkRepository),
            ObserveLiveTrafficUseCase(trafficRepository),
            session,
            networkSecuritySession,
            AlertSession(session, networkSecuritySession),
            visits,
            uiHints,
        )
    }

    private val visits = FakeAlertsVisitRepository()
    private val uiHints = FakeUiHintsRepository()

    private val networkSecuritySource = FakeNetworkSecuritySource()
    private val networkSecuritySession =
        NetworkSecuritySession(
            ObserveNetworkSecurityUseCase(networkSecuritySource, FakeClock(), TestFindingRules.network),
        )

    private val installedApps = FakeInstalledAppsRepository()
    private val marks = FakeFindingMarkRepository()
    private val clock = FakeClock()
    private val session by lazy {
        AppScanSession(
            ScanAppsUseCase(
                installedApps,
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

    private val productAreas = ProductAreaId.entries.map { id ->
        ProductArea(id, Availability.Planned(ReleaseVersion(0, 2)))
    }

    /**
     * TC-V096-006 (V0.96 UX-07): the first dashboard shows the full privacy card and records that it was shown; a later
     * dashboard (a new ViewModel) shows the one-line row.
     */
    @Test
    fun theFullPrivacyCardOnTheFirstLaunchThenTheRow() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(true, (awaitItem() as DashboardUiState.Content).privacyCardFull)
        }
        assertEquals(true, uiHints.value.privacyCardSeen)

        val later = DashboardViewModel(
            GetDashboardModulesUseCase(repository),
            ObserveNetworkStatusUseCase(networkRepository),
            ObserveLiveTrafficUseCase(trafficRepository),
            session,
            networkSecuritySession,
            AlertSession(session, networkSecuritySession),
            visits,
            uiHints,
        )
        // The fake repository replays its last result, so the later dashboard goes straight to its content.
        later.uiState.test {
            assertEquals(false, (expectMostRecentItem() as DashboardUiState.Content).privacyCardFull)
        }
    }

    /** TC-V01-003: Loading, then Content with the product areas. */
    @Test
    fun emitsLoadingThenContent() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Success(productAreas))

            assertEquals(DashboardUiState.Content(productAreas), awaitItem())
        }
    }

    /** TC-V01-004: Error on repository failure, then Content after retry. */
    @Test
    fun emitsErrorOnFailureAndRecoversOnRetry() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Failure(DomainError.DataUnavailable))
            assertEquals(DashboardUiState.Error, awaitItem())

            repository.reset()
            viewModel.onRetry()
            assertEquals(DashboardUiState.Loading, awaitItem())

            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas), awaitItem())
        }
    }

    /** TC-V02-008: the Network card summary follows the live network status. */
    @Test
    fun networkSummaryFollowsTheNetworkStatus() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas, networkSummary = null), awaitItem())

            networkRepository.send(NetworkTestData.network(Transport.WIFI), NetworkTestData.wifi())
            assertEquals(
                NetworkCardSummary(
                    listOf(
                        R.string.feature_dashboard_network_wifi,
                        R.string.feature_dashboard_network_internet_verified,
                    ),
                ),
                (awaitItem() as DashboardUiState.Content).networkSummary,
            )

            // Airplane mode and the lost network arrive as separate updates, so "No connection" may show briefly
            // first, as it can on a device. Wait for the settled summary; Turbine fails the test if it never comes.
            networkRepository.sendAirplaneMode(true)
            networkRepository.sendDefaultNetwork(null)
            val airplane = NetworkCardSummary(listOf(R.string.feature_dashboard_network_airplane_mode))
            while ((awaitItem() as DashboardUiState.Content).networkSummary != airplane) {
                // Skip intermediate states.
            }
        }
    }

    /** A network error never hides the dashboard: the card just shows no summary. */
    @Test
    fun networkErrorLeavesTheSummaryEmpty() = runTest {
        networkRepository.defaultNetworkFailure = IllegalStateException("platform error")
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(DashboardUiState.Content(productAreas, networkSummary = null), awaitItem())
        }
    }

    @Test
    fun initialValueIsLoadingBeforeAnyCollector() {
        assertEquals(DashboardUiState.Loading, viewModel.uiState.value)
    }

    /** TC-V03-008 (FR-DASH-006): the Traffic card summary follows the live rate. */
    @Test
    fun trafficSummaryFollowsTheLiveRate() = runTest {
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            assertEquals(null, (awaitItem() as DashboardUiState.Content).trafficSummary)

            trafficRepository.send(TrafficTestData.counters(atMillis = 0, totalDown = 0, totalUp = 0))
            assertEquals(TrafficCardSummary.Measuring, (awaitItem() as DashboardUiState.Content).trafficSummary)

            trafficRepository.send(
                TrafficTestData.counters(atMillis = 2_000, totalDown = 2_400_000, totalUp = 160_000),
            )
            assertEquals(
                TrafficCardSummary.Live(downloadBytesPerSecond = 1_200_000.0, uploadBytesPerSecond = 80_000.0),
                (awaitItem() as DashboardUiState.Content).trafficSummary,
            )
        }
    }

    /**
     * TC-V05-013 (dashboard part), OD-047: the App Security card follows the process's last scan, and the dashboard
     * never starts one.
     */
    @Test
    fun appSecuritySummaryFollowsTheLastScanAndTheDashboardNeverScans() = runTest {
        installedApps.apps = listOf(AppSecurityTestData.app(packageName = "com.example.debug", debuggable = true))
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            val before = awaitItem() as DashboardUiState.Content
            assertEquals(AppSecurityCardSummary.NotChecked, before.appSecuritySummary)
            assertEquals("The dashboard read no apps", 0, installedApps.scans)

            session.scan() // As App Security does while it is visible.

            val after = expectMostRecentItem() as DashboardUiState.Content
            assertEquals(AppSecurityCardSummary.Counts(0, 1, 0), after.appSecuritySummary)
            assertEquals(1, installedApps.scans)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** V0.5 step 12, TC-V05-023: after Delete all the card asks to check again; no earlier mark is shown. */
    @Test
    fun afterDeleteAllTheCardAsksToCheckAgain() = runTest {
        installedApps.apps = listOf(AppSecurityTestData.app(packageName = "com.example.debug", debuggable = true))
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            awaitItem()
            val app = (session.scan() as DomainResult.Success).value.apps.single()
            session.update(MarkChange.Mark(app, app.findings.single(), MarkStatus.DISMISSED))
            assertEquals(
                AppSecurityCardSummary.Counts(0, 0, 1),
                (expectMostRecentItem() as DashboardUiState.Content).appSecuritySummary,
            )

            DeleteAllDataUseCase(
                FakeUsageHistoryRepository(),
                FakeHistorySettingsRepository(),
                marks,
                clock,
                HistoryWriteLock(),
                session,
            )()

            assertEquals(
                AppSecurityCardSummary.NotChecked,
                (expectMostRecentItem() as DashboardUiState.Content).appSecuritySummary,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * TC-V06-007 (FR-DASH-005, V0.6 step 7): the Network Security card follows the screen's last check in this
     * process; the dashboard itself never reads the network for it.
     */
    @Test
    fun networkSecuritySummaryFollowsTheScreensLastCheckAndTheDashboardNeverReads() = runTest {
        networkSecuritySource.send(NetworkSecurityTestData.openWifi)
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            val before = awaitItem() as DashboardUiState.Content
            assertEquals(NetworkSecurityCardSummary.NotChecked, before.networkSecuritySummary)
            assertEquals("The dashboard reads no network security data", 0, networkSecuritySource.subscribers.value)

            // As the Network Security screen does while it is visible.
            val screen = backgroundScope.launch { networkSecuritySession.checks().collect {} }

            val after = awaitItem() as DashboardUiState.Content
            assertEquals(
                NetworkSecurityCardSummary.LastCheck(onWifi = true, findings = 1),
                after.networkSecuritySummary,
            )
            screen.cancel()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * TC-V07-013 (V0.7 step 11, OD-072): the Security Alerts card shows the alert center's counts from the last
     * checks of this process; the dashboard itself never scans or reads the network for it.
     */
    @Test
    fun securityAlertsSummaryFollowsTheLastChecksAndTheDashboardNeverChecks() = runTest {
        installedApps.apps = listOf(AppSecurityTestData.app(packageName = "com.example.debug", debuggable = true))
        networkSecuritySource.send(NetworkSecurityTestData.openWifi)
        viewModel.uiState.test {
            assertEquals(DashboardUiState.Loading, awaitItem())
            repository.emit(DomainResult.Success(productAreas))
            val before = awaitItem() as DashboardUiState.Content
            assertEquals(SecurityAlertsCardSummary.NotChecked, before.securityAlertsSummary)
            assertEquals("The dashboard read no apps", 0, installedApps.scans)
            assertEquals("The dashboard reads no network security data", 0, networkSecuritySource.subscribers.value)

            // As the alert center does while it is visible.
            val screen = backgroundScope.launch { networkSecuritySession.checks().collect {} }
            session.scan()

            // The app scan and the network check arrive one after the other: wait for both (R-08 and NS-01).
            val expected = SecurityAlertsCardSummary.Counts(reviewRecommended = 0, forYourInformation = 2, marked = 0)
            var summary = (expectMostRecentItem() as DashboardUiState.Content).securityAlertsSummary
            while (summary != expected) summary = (awaitItem() as DashboardUiState.Content).securityAlertsSummary
            assertEquals(expected, summary)
            screen.cancel()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
