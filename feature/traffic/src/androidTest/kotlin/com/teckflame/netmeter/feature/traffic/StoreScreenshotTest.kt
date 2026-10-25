package com.teckflame.netmeter.feature.traffic

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import com.teckflame.netmeter.testing.screenshot.StoreFixtures
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshots of Traffic (API 37, light, 100 %): the "Now" rates and the
 * per-app entry with Usage Access allowed (`store-06-traffic`), and App usage for today with a few apps
 * (`store-07-appusage`). Invented names only ([StoreFixtures.USAGE_NAMES]) and a system component row (its own
 * label). [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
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
    private val rows = StoreFixtures.USAGE_NAMES.mapIndexed { index, name ->
        val factor = (StoreFixtures.USAGE_NAMES.size - index).toLong()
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

    @Test
    fun storeScreenshots() {
        screenshots.captureStore(
            listOf(
                Shot("store-06-traffic", scroll = false, dialog = false) {
                    TrafficScreen(
                        uiState = TrafficUiState(live = live, usageAccess = UsageAccess.GRANTED),
                        onNavigateUp = {},
                        onRetry = {},
                        onOpenAppUsage = {},
                        onOpenUsageHistory = {},
                        onSetUpUsageAccess = {},
                    )
                },
                Shot("store-07-appusage", scroll = false, dialog = false) {
                    AppUsageScreen(
                        uiState = AppUsageUiState(UsageRange.TODAY, AppUsageContent.Content(device, rows)),
                        onNavigateUp = {},
                        onRefresh = {},
                        onRangeSelected = {},
                        onSetUpUsageAccess = {},
                        loadIcon = { _, _ -> null },
                    )
                },
            ),
        )
    }
}
