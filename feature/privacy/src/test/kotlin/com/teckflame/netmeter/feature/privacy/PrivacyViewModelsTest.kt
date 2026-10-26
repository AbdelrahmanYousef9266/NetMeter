package com.teckflame.netmeter.feature.privacy

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.domain.usecase.UpdateFindingMarksUseCase
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeInstalledAppsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUiHintsRepository
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.core.testing.time.FakeClock
import com.teckflame.netmeter.feature.privacy.navigation.CapabilityAppsDestination
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import java.io.IOException
import com.teckflame.netmeter.core.findingui.R as FindingR

/**
 * TC-V05-013, -016, -021 (UI logic; UI-SCR-040, OD-047): Privacy Monitor shows the **same** scan as App Security
 * (the process's one session, no second scan), scans only while visible and cancels when hidden, keeps the last
 * result while scanning and after a failure, and keeps the card and the pre-installed section in saved state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrivacyViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val installed = FakeInstalledAppsRepository(
        listOf(
            app(packageName = "com.example.reader", specialAccess = access(SpecialAccess.ACCESSIBILITY)),
            app(
                packageName = "com.example.system",
                preinstalled = true,
                specialAccess = access(SpecialAccess.ACCESSIBILITY),
            ),
        ),
    )
    private val marks = FakeFindingMarkRepository()
    private val clock = FakeClock()
    private val session by lazy {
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
    private val display = object : PrivacyDisplaySource {
        override suspend fun label(packageName: String) = "Name of $packageName"

        override suspend fun icon(packageName: String, sizePx: Int): ImageBitmap? = null
    }
    private var savedState = SavedStateHandle()
    private val checksCard = ChecksCardUseCase(FakeUiHintsRepository())
    private val privacy by lazy {
        PrivacyViewModel(savedState, session, GetCapabilityViewUseCase(), { 36 }, display, checksCard)
    }
    private val accessibilityKey = Capability.Special(SpecialAccess.ACCESSIBILITY).key
    private var appsState = SavedStateHandle(mapOf(CapabilityAppsDestination.CAPABILITY to accessibilityKey))
    private val apps by lazy { CapabilityAppsViewModel(appsState, session, GetCapabilityViewUseCase(), display) }

    private fun TestScope.collect(vararg flows: Flow<*>) {
        flows.forEach { flow -> backgroundScope.launch { flow.collect {} } }
        runCurrent()
    }

    @Test
    fun showsTheSameScanAsAppSecurityWithoutScanningAgain() = runTest(mainDispatcherRule.testDispatcher) {
        collect(privacy.uiState)
        session.scan() // As App Security does while it is visible.
        runCurrent()

        val overview = (privacy.uiState.value.content as ScanContent.Result).value
        val accessibility = overview.specialAccess.first { it.capability.key == accessibilityKey }
        assertEquals(2, accessibility.count)
        assertEquals("Privacy Monitor read nothing itself", 1, installed.scans)
    }

    /** V0.7 step 10 (plan §3.4): without Usage Access the screen says why NetMeter didn't compare access with data. */
    @Test
    fun saysWhyDataUseWasNotComparedWithoutUsageAccess() = runTest(mainDispatcherRule.testDispatcher) {
        collect(privacy.uiState)
        session.scan()
        runCurrent()

        val overview = (privacy.uiState.value.content as ScanContent.Result).value
        assertEquals(UiText(FindingR.string.core_findingui_status_no_usage_access), overview.correlationStatus)
    }

    @Test
    fun scansOnlyWhileVisible() = runTest(mainDispatcherRule.testDispatcher) {
        collect(privacy.uiState)
        advanceTimeBy(60_000)
        assertEquals(0, installed.scans)
        assertEquals(ScanContent.Loading, privacy.uiState.value.content)

        privacy.onVisible()
        privacy.onHidden()
        runCurrent()
        assertEquals("Cancelled before it read anything", ScanContent.Loading, privacy.uiState.value.content)

        privacy.onVisible()
        runCurrent()
        assertEquals("Only the second scan read the apps", 1, installed.scans)
        assertTrue(privacy.uiState.value.content is ScanContent.Result)
    }

    @Test
    fun lastResultStaysAfterAFailedScanAndAFirstFailureIsAnError() = runTest(mainDispatcherRule.testDispatcher) {
        collect(privacy.uiState)
        installed.failNextRead = IOException("package list")
        privacy.onVisible()
        runCurrent()
        assertEquals(ScanContent.Error, privacy.uiState.value.content)

        privacy.onCheckAgain()
        runCurrent()
        installed.failNextRead = IOException("package list")
        privacy.onCheckAgain()
        runCurrent()
        val result = privacy.uiState.value.content as ScanContent.Result
        assertTrue(result.progress.failed)
        assertEquals(8, result.value.specialAccess.size)
    }

    @Test
    fun limitsCardIsKeptAndRestored() = runTest(mainDispatcherRule.testDispatcher) {
        savedState = SavedStateHandle(mapOf("limitsExpanded" to false))
        collect(privacy.uiState)
        assertFalse(privacy.uiState.value.limitsExpanded)

        privacy.onToggleLimits()
        runCurrent()
        assertTrue(privacy.uiState.value.limitsExpanded)
        assertEquals(true, savedState.get<Boolean>("limitsExpanded"))
    }

    @Test
    fun capabilityListComesFromTheRouteAndKeepsThePreInstalledSection() = runTest(mainDispatcherRule.testDispatcher) {
        collect(apps.uiState)
        apps.onVisible()
        runCurrent()

        assertEquals(Capability.Special(SpecialAccess.ACCESSIBILITY), apps.capability)
        val list = (apps.uiState.value.content as ScanContent.Result).value
        assertEquals(listOf("com.example.reader"), list.apps.map { it.packageName })
        assertEquals(listOf("com.example.system"), list.preinstalled.map { it.packageName })
        assertFalse(apps.uiState.value.preinstalledExpanded)

        apps.onTogglePreinstalled()
        runCurrent()
        assertTrue(apps.uiState.value.preinstalledExpanded)
        assertEquals(true, appsState.get<Boolean>("preinstalledExpanded"))
        assertEquals("Name of x", apps.label("x"))
        assertEquals(null, apps.icon("x", 40))
    }

    @Test
    fun capabilityListIsRestoredAfterProcessDeath() = runTest(mainDispatcherRule.testDispatcher) {
        appsState = SavedStateHandle(
            mapOf(CapabilityAppsDestination.CAPABILITY to "permission:CAMERA", "preinstalledExpanded" to true),
        )
        collect(apps.uiState)

        assertEquals("permission:CAMERA", apps.capability.key)
        assertTrue(apps.uiState.value.preinstalledExpanded)
    }
}
