package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * TC-V04-012 (UI-SCR-022, UI/UX spec §3c): every state with the approved copy, app names looked up at display time,
 * removed apps by package name, the copying-stopped note, and the period controls.
 */
@RunWith(AndroidJUnit4::class)
class UsageHistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val browser = AppUsageRowUi(
        key = "pkg:com.example.browser",
        title = RowTitle.Package("com.example.browser"),
        packageName = "com.example.browser",
        totalBytes = 2_000_000,
        wifiBytes = 2_000_000,
        mobileBytes = 0,
        foregroundBytes = 2_000_000,
        backgroundBytes = 0,
    )
    private val removed = browser.copy(key = "pkg:com.example.gone", title = RowTitle.Package("com.example.gone"))
    private val system = browser.copy(
        key = "cat:SYSTEM_COMPONENT",
        title = RowTitle.Label(R.string.feature_traffic_identity_system_component),
        packageName = null,
    )

    private fun report(
        rows: List<AppUsageRowUi> = listOf(browser),
        hasData: Boolean = true,
        canGoBack: Boolean = true,
        canGoForward: Boolean = false,
    ) = UsageHistoryContent.Report(
        from = LocalDate.of(2026, 10, 6),
        toExclusive = LocalDate.of(2026, 10, 7),
        device = DeviceUsage(ByteCounts(3_000_000, 0), ByteCounts.ZERO),
        rows = rows,
        hasData = hasData,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
    )

    private fun history(
        state: UsageHistoryUiState,
        onPeriod: (HistoryPeriod) -> Unit = {},
        onPrevious: () -> Unit = {},
        onNext: () -> Unit = {},
        onRetry: () -> Unit = {},
        onSetUp: () -> Unit = {},
    ) {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) {
                UsageHistoryScreen(
                    uiState = state,
                    onNavigateUp = {},
                    onPeriodSelected = onPeriod,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onRetry = onRetry,
                    onSetUpUsageAccess = onSetUp,
                    loadIcon = { _, _ -> null },
                    loadLabel = { packageName -> if (packageName == "com.example.browser") "Browser" else null },
                )
            }
        }
    }

    private fun scrollTo(text: String) {
        composeRule.onNodeWithTag(TrafficTestTags.HISTORY_LIST).performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun reportShowsTitlePeriodsHeaderRowsAndFooter() {
        history(UsageHistoryUiState(content = report(rows = listOf(browser, removed, system))))

        composeRule.onNodeWithText("Usage history").assertIsDisplayed()
        listOf("Day", "Week", "Month").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        scrollTo("Whole device: Wi-Fi")
        composeRule.onNodeWithText("Whole device: Wi-Fi", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Browser", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("com.example.gone (removed)", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("System component", substring = true).assertExists()
        scrollTo("Android records usage in 2-hour periods")
        composeRule.onNodeWithText(
            "Android records usage in 2-hour periods, so values near midnight may be counted on the neighbouring " +
                "day. NetMeter copies each day from Android after the day ends, when you open the app.",
        ).assertIsDisplayed()
    }

    @Test
    fun noHistoryYet() {
        history(UsageHistoryUiState(content = UsageHistoryContent.NoHistoryYet))

        composeRule.onNodeWithText(
            "No history yet. NetMeter copies each day's usage from Android after the day ends, when you open the app.",
        ).assertIsDisplayed()
    }

    @Test
    fun periodWithoutData() {
        history(UsageHistoryUiState(content = report(rows = emptyList(), hasData = false)))

        composeRule.onNodeWithText("No data recorded for this period.").assertIsDisplayed()
    }

    @Test
    fun errorWithTryAgain() {
        var retries = 0
        history(UsageHistoryUiState(content = UsageHistoryContent.Error), onRetry = { retries++ })

        composeRule.onNodeWithText("Couldn't read your history.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun loadingHasADescription() {
        history(UsageHistoryUiState(content = UsageHistoryContent.Loading))

        composeRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    /** FR-TRAFFIC-010, OD-039: the stored days stay; the note says since when copying stopped. */
    @Test
    fun copyStoppedNoteWithDateAndSetUp() {
        var setUp = 0
        history(
            UsageHistoryUiState(content = report(), copyStatus = HistoryCopyStatus.Stopped(LocalDate.of(2026, 10, 7))),
            onSetUp = { setUp++ },
        )

        composeRule.onNodeWithText("History stopped on", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("because Usage Access is off.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Set up").performClick()
        assertEquals(1, setUp)
        composeRule.onNodeWithContentDescription("Browser", substring = true).assertExists()
    }

    @Test
    fun copyStoppedWithoutADateUsesTheUsageAccessText() {
        history(UsageHistoryUiState(content = report(), copyStatus = HistoryCopyStatus.Stopped(null)))

        composeRule.onNodeWithText("Per-app data usage needs Usage Access.").assertIsDisplayed()
    }

    @Test
    fun periodControlsReportChoicesAndRespectLimits() {
        val selected = mutableListOf<HistoryPeriod>()
        var previous = 0
        history(
            UsageHistoryUiState(content = report(canGoBack = true, canGoForward = false)),
            onPeriod = { selected += it },
            onPrevious = { previous++ },
        )

        composeRule.onNodeWithText("Week").performClick()
        composeRule.onNodeWithText("Month").performClick()
        composeRule.onNodeWithContentDescription("Previous period").assertIsEnabled().performClick()
        composeRule.onNodeWithContentDescription("Next period").assertIsNotEnabled()

        assertEquals(listOf(HistoryPeriod.WEEK, HistoryPeriod.MONTH), selected)
        assertEquals(1, previous)
    }
}
