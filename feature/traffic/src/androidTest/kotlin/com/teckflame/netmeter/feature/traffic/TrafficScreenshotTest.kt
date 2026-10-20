package com.teckflame.netmeter.feature.traffic

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * V0.95 step 7 (TC-V095-009; W-V03-001, W-V04-001): Traffic (with and without Usage Access), App usage, the Usage
 * Access explanation (and its help after a failed attempt), Usage history with its "history stopped" note, and the
 * export warning (only shown, never confirmed). Made-up app names. [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class TrafficScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val live = LiveSection.Live(
        rates = TrafficRates(
            total = ByteRate(1_200_000.0, 80_000.0),
            mobile = Fact.Known(ByteRate(400.0, 100.0)),
            otherNetworks = Fact.Known(ByteRate(1_199_600.0, 79_900.0)),
        ),
        session = ByteCounts(245_000_000, 3_400_000),
    )
    private val device = DeviceUsage(ByteCounts(1_200_000_000, 80_000_000), ByteCounts(240_000_000, 5_000_000))
    private val rows = APP_NAMES.mapIndexed { index, name ->
        val factor = (APP_NAMES.size - index).toLong()
        AppUsageRowUi(
            key = "app:$index",
            title = RowTitle.Name(name),
            packageName = null,
            totalBytes = 62_000_000L * factor,
            wifiBytes = 56_000_000L * factor,
            mobileBytes = 6_000_000L * factor,
            foregroundBytes = 58_000_000L * factor,
            backgroundBytes = 4_000_000L * factor,
        )
    } + AppUsageRowUi(
        key = "system",
        title = RowTitle.Label(R.string.feature_traffic_identity_system_component),
        packageName = null,
        totalBytes = 4_000_000,
        wifiBytes = 4_000_000,
        mobileBytes = 0,
        foregroundBytes = 0,
        backgroundBytes = 4_000_000,
    )

    @Composable
    private fun Traffic(usageAccess: UsageAccess) {
        TrafficScreen(
            uiState = TrafficUiState(live = live, usageAccess = usageAccess),
            onNavigateUp = {},
            onRetry = {},
            onOpenAppUsage = {},
            onOpenUsageHistory = {},
            onSetUpUsageAccess = {},
        )
    }

    @Composable
    private fun Rationale(showRestrictedHelp: Boolean) {
        UsageAccessRationaleScreen(
            showRestrictedHelp = showRestrictedHelp,
            onNavigateUp = {},
            onContinue = {},
            onNotNow = {},
            onOpenAppInfo = {},
        )
    }

    @Composable
    private fun History(export: HistoryExportUiState = HistoryExportUiState()) {
        UsageHistoryScreen(
            uiState = UsageHistoryUiState(
                period = HistoryPeriod.WEEK,
                content = UsageHistoryContent.Report(
                    from = LocalDate.of(2026, 10, 5),
                    toExclusive = LocalDate.of(2026, 10, 12),
                    device = device,
                    rows = rows,
                    hasData = true,
                    canGoBack = true,
                    canGoForward = false,
                ),
                copyStatus = HistoryCopyStatus.Stopped(LocalDate.of(2026, 10, 12)),
            ),
            onNavigateUp = {},
            onPeriodSelected = {},
            onPrevious = {},
            onNext = {},
            onRetry = {},
            onSetUpUsageAccess = {},
            loadIcon = { _, _ -> null },
            loadLabel = { null },
            export = export,
        )
    }

    @Test
    fun screenshots() {
        screenshots.capture(
            "traffic",
            listOf(
                Shot("traffic") { Traffic(UsageAccess.GRANTED) },
                Shot("traffic-no-usage-access") { Traffic(UsageAccess.NOT_GRANTED) },
                Shot("appusage") {
                    AppUsageScreen(
                        uiState = AppUsageUiState(UsageRange.TODAY, AppUsageContent.Content(device, rows)),
                        onNavigateUp = {},
                        onRefresh = {},
                        onRangeSelected = {},
                        onSetUpUsageAccess = {},
                        loadIcon = { _, _ -> null },
                    )
                },
                Shot("usage-access") { Rationale(showRestrictedHelp = false) },
                Shot("usage-access-help") { Rationale(showRestrictedHelp = true) },
                Shot("history") { History() },
                Shot("history-export-dialog", scroll = false) { History(HistoryExportUiState(confirming = true)) },
            ),
        )
    }

    private companion object {
        val APP_NAMES = listOf("Example Browser", "Example Maps", "Example Music", "Example Mail", "Example Photos")
    }
}
