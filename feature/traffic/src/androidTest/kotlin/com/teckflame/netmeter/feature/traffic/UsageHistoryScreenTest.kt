package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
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
 * removed apps by package name, the copying-stopped note, and the period controls. TC-V04-011 (OD-035): Export,
 * its warning, and its results.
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
        export: HistoryExportUiState = HistoryExportUiState(),
        exportActions: HistoryExportActions = HistoryExportActions(),
    ) {
        composeRule.setContent {
            NetMeterTheme {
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
                    export = export,
                    exportActions = exportActions,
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
                "day. NetLucid copies each day from Android after the day ends, when you open the app.",
        ).assertIsDisplayed()
    }

    @Test
    fun noHistoryYet() {
        history(UsageHistoryUiState(content = UsageHistoryContent.NoHistoryYet))

        composeRule.onNodeWithText(
            "No history yet. NetLucid copies each day's usage from Android after the day ends, when you open the app.",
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

    /** TC-V04-011, OD-035: "Export" asks first; the warning has the approved text and "Cancel" before "Export". */
    @Test
    fun exportOpensTheWarning() {
        var exports = 0
        history(UsageHistoryUiState(content = report()), exportActions = HistoryExportActions(onExport = { exports++ }))

        composeRule.onNodeWithContentDescription("Export usage history").assertIsEnabled().performClick()

        assertEquals(1, exports)
    }

    @Test
    fun exportWarningTextAndButtons() {
        var dismissed = 0
        var confirmed = 0
        history(
            UsageHistoryUiState(content = report()),
            export = HistoryExportUiState(confirming = true),
            exportActions = HistoryExportActions(onDismiss = { dismissed++ }, onConfirm = { confirmed++ }),
        )

        composeRule.onNodeWithText("Export usage history?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "The file lists the apps you use and how much data each one used on each day. Once saved, it is " +
                "outside NetLucid's control: anyone or any app that can open the file can read it, and saving it to " +
                "a cloud folder uploads it.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNode(hasText("Export") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, dismissed)
        assertEquals(1, confirmed)
    }

    @Test
    fun exportIsDisabledWithoutHistory() {
        history(UsageHistoryUiState(content = UsageHistoryContent.NoHistoryYet))

        composeRule.onNodeWithContentDescription("Export usage history").assertIsNotEnabled()
    }

    @Test
    fun exportResultsAreShownOnce() {
        var shown = 0
        history(
            UsageHistoryUiState(content = report()),
            export = HistoryExportUiState(message = ExportMessage.EXPORTED),
            exportActions = HistoryExportActions(onMessageShown = { shown++ }),
        )

        composeRule.onNodeWithText("Usage history exported.").assertIsDisplayed()
        assertEquals(1, shown)
    }

    /** While the file is written, Export shows progress and cannot be pressed. */
    @Test
    fun exportShowsProgressWhileWriting() {
        var exports = 0
        history(
            UsageHistoryUiState(content = report()),
            export = HistoryExportUiState(inProgress = true),
            exportActions = HistoryExportActions(onExport = { exports++ }),
        )

        composeRule.onNodeWithContentDescription("Exporting usage history", useUnmergedTree = true).assertExists()
        composeRule.onNode(hasContentDescription("Export usage history") and hasClickAction())
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, exports)
    }

    @Test
    fun exportFailureIsShown() {
        history(UsageHistoryUiState(content = report()), export = HistoryExportUiState(message = ExportMessage.FAILED))

        composeRule.onNodeWithText("Couldn't export usage history.").assertIsDisplayed()
    }
}
