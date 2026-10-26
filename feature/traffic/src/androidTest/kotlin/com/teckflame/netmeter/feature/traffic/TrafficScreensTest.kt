package com.teckflame.netmeter.feature.traffic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TrafficRates
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V03-008 (UI-SCR-011, -020, -021): every state renders the approved copy of the UI/UX specification §3b, and
 * user events reach their callbacks. No score, "safe", "secure", or "protected".
 */
@RunWith(AndroidJUnit4::class)
class TrafficScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val liveRates = TrafficRates(
        total = ByteRate(1_200_000.0, 80_000.0),
        mobile = Fact.Known(ByteRate(400.0, 100.0)),
        otherNetworks = Fact.Unavailable(UnavailableReason.NotProvided),
    )

    private fun traffic(
        state: TrafficUiState,
        onOpenAppUsage: () -> Unit = {},
        onSetUp: () -> Unit = {},
        onRetry: () -> Unit = {},
        onOpenUsageHistory: () -> Unit = {},
    ) {
        composeRule.setContent {
            NetMeterTheme {
                TrafficScreen(
                    state,
                    onNavigateUp = {},
                    onRetry = onRetry,
                    onOpenAppUsage = onOpenAppUsage,
                    onOpenUsageHistory = onOpenUsageHistory,
                    onSetUpUsageAccess = onSetUp,
                )
            }
        }
    }

    private fun scrollToTrafficText(text: String) {
        composeRule.onNodeWithTag(TrafficTestTags.LIST).performScrollToNode(hasText(text))
    }

    @Test
    fun liveRatesSessionAndExplanation() {
        traffic(
            TrafficUiState(live = LiveSection.Live(liveRates, ByteCounts(245_000_000, 3_400_000)), vpnActive = true),
        )

        listOf(
            "Traffic",
            "Now",
            "Live rates are for the whole device. Android doesn't let apps see other apps' live traffic.",
            "A VPN is active. Android may count VPN traffic twice in these totals.",
            "Since you opened this screen",
        ).forEach { text ->
            if (text != "Traffic") scrollToTrafficText(text)
            composeRule.onNodeWithText(text).assertIsDisplayed()
        }
        // Each row is one TalkBack item, "label, value", with units in words (its texts are not separate nodes).
        listOf(
            "Download, 1.2 megabytes per second",
            "Upload, 80 kilobytes per second",
            "Mobile data, download 0.4 kilobytes per second, upload 0.1 kilobytes per second",
            "Other networks (Wi-Fi, Ethernet, VPN), Not provided by this device",
            "Downloaded, 245 megabytes",
            "Uploaded, 3.4 megabytes",
        ).forEach { description ->
            composeRule.onNodeWithTag(TrafficTestTags.LIST).performScrollToNode(hasContentDescription(description))
            composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
        }
    }

    @Test
    fun measuringBeforeTheSecondReading() {
        traffic(TrafficUiState(live = LiveSection.Measuring(ByteCounts.ZERO)))

        composeRule.onNodeWithContentDescription("Download, Measuring…").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Upload, Measuring…").assertIsDisplayed()
    }

    @Test
    fun notProvidedAndErrorStates() {
        var retries = 0
        traffic(TrafficUiState(live = LiveSection.Error), onRetry = { retries++ })
        composeRule.onNodeWithText("Couldn't read traffic counters.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun notProvidedState() {
        traffic(TrafficUiState(live = LiveSection.NotProvided, usageAccess = UsageAccess.NOT_GRANTED))

        composeRule.onNodeWithText("This device doesn't provide traffic counters.").assertIsDisplayed()
        scrollToTrafficText("Per-app data usage needs Usage Access.")
        composeRule.onNodeWithText("Per-app data usage needs Usage Access.").assertIsDisplayed()
    }

    @Test
    fun perAppSectionWithoutAndWithUsageAccess() {
        var setUp = 0
        traffic(TrafficUiState(usageAccess = UsageAccess.NOT_GRANTED), onSetUp = { setUp++ })
        scrollToTrafficText("Set up")
        composeRule.onNodeWithText("Per-app data usage").assertIsDisplayed()
        composeRule.onNodeWithText("Set up").performClick()
        assertEquals(1, setUp)
    }

    /** UI-SCR-020 (V0.4): "Usage history" is shown with or without Usage Access (OD-039) and opens UI-SCR-022. */
    @Test
    fun usageHistoryEntryIsAlwaysShownAndOpensTheHistory() {
        var opened = 0
        traffic(TrafficUiState(usageAccess = UsageAccess.NOT_GRANTED), onOpenUsageHistory = { opened++ })
        scrollToTrafficText("By day, week, and month")
        composeRule.onNodeWithText("Usage history").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun perAppSectionWithUsageAccessOpensAppUsage() {
        var opened = 0
        traffic(TrafficUiState(usageAccess = UsageAccess.GRANTED), onOpenAppUsage = { opened++ })
        scrollToTrafficText("Today and the last 24 hours, by app")
        composeRule.onNodeWithText("App usage").performClick()
        assertEquals(1, opened)
    }

    private fun appUsage(
        content: AppUsageContent,
        onRefresh: () -> Unit = {},
        onRange: (UsageRange) -> Unit = {},
        onSetUp: () -> Unit = {},
    ) {
        composeRule.setContent {
            NetMeterTheme {
                AppUsageScreen(
                    uiState = AppUsageUiState(UsageRange.TODAY, content),
                    onNavigateUp = {},
                    onRefresh = onRefresh,
                    onRangeSelected = onRange,
                    onSetUpUsageAccess = onSetUp,
                    loadIcon = { _, _ -> null },
                )
            }
        }
    }

    /** One named app and one row for each label (UI-SCR-021). */
    private val sampleContent =
        AppUsageContent.Content(
            device = DeviceUsage(ByteCounts(1_200_000_000, 80_000_000), ByteCounts(240_000_000, 5_000_000)),
            rows = listOf(
                AppUsageRowUi(
                    "app:b",
                    RowTitle.Name("Browser"),
                    "com.example.browser",
                    312_000_000,
                    280_000_000,
                    32_000_000,
                    290_000_000,
                    22_000_000,
                ),
                AppUsageRowUi(
                    "system",
                    RowTitle.Label(R.string.feature_traffic_identity_system_component),
                    null,
                    4_000_000,
                    4_000_000,
                    0,
                    0,
                    4_000_000,
                ),
                AppUsageRowUi(
                    "removed",
                    RowTitle.Label(R.string.feature_traffic_identity_removed_app),
                    null,
                    3_000_000,
                    3_000_000,
                    0,
                    0,
                    3_000_000,
                ),
                AppUsageRowUi(
                    "tethering",
                    RowTitle.Label(R.string.feature_traffic_identity_tethering),
                    null,
                    2_000_000,
                    0,
                    2_000_000,
                    0,
                    2_000_000,
                ),
                AppUsageRowUi(
                    "notVisible",
                    RowTitle.Label(R.string.feature_traffic_identity_not_visible),
                    null,
                    1_000_000,
                    1_000_000,
                    0,
                    0,
                    1_000_000,
                ),
            ),
        )

    private fun scrollToAppUsageText(text: String) {
        composeRule.onNodeWithTag(TrafficTestTags.APP_USAGE_LIST).performScrollToNode(hasText(text))
    }

    @Test
    fun appUsageRowsHeaderLabelsAndFooter() {
        appUsage(sampleContent)

        listOf(
            "App usage",
            "Today",
            "Last 24 hours",
            // V0.96 step 5: the whole-device line as segments (UsageSegments), the separator ending its segment.
            "Whole device:",
            "Wi-Fi 1.28\u00A0GB\u00A0·",
            "Mobile data 245\u00A0MB",
            "Includes other users and profiles.",
            "Android records per-app usage in 2-hour periods, so recent values are estimates. Apps in a work " +
                "profile or Secure Folder aren't included. NetLucid names apps that have an icon in your app list; " +
                "others are grouped under a label.",
        ).forEach { text ->
            if (text != "App usage") scrollToAppUsageText(text)
            composeRule.onNodeWithText(text).assertIsDisplayed()
        }
        // Each app row is one TalkBack item (UI-SCR-021); the labels are the honest ones of FR-TRAFFIC-009.
        listOf(
            "Browser, 312 megabytes. Wi-Fi 280 megabytes, mobile data 32 megabytes. " +
                "Foreground 290 megabytes, background 22 megabytes.",
            "System component, 4.0 megabytes. Wi-Fi 4.0 megabytes, mobile data 0 megabytes. " +
                "Foreground 0 megabytes, background 4.0 megabytes.",
            "Removed app, 3.0 megabytes.",
            "Hotspot / tethering, 2.0 megabytes.",
            "Other app (not visible to NetLucid), 1.0 megabytes.",
        ).forEach { description ->
            val matcher = hasContentDescription(description, substring = true)
            composeRule.onNodeWithTag(TrafficTestTags.APP_USAGE_LIST).performScrollToNode(matcher)
            composeRule.onNode(matcher).assertIsDisplayed()
        }
    }

    @Test
    fun appUsageEmptyNotGrantedAndErrorStates() {
        var refreshes = 0
        var setUp = 0
        val content = androidx.compose.runtime.mutableStateOf<AppUsageContent>(
            AppUsageContent.Content(null, emptyList()),
        )
        composeRule.setContent {
            NetMeterTheme {
                AppUsageScreen(
                    uiState = AppUsageUiState(UsageRange.TODAY, content.value),
                    onNavigateUp = {},
                    onRefresh = { refreshes++ },
                    onRangeSelected = {},
                    onSetUpUsageAccess = { setUp++ },
                    loadIcon = { _, _ -> null },
                )
            }
        }
        composeRule.onNodeWithText("No data usage recorded for this period.").assertIsDisplayed()

        content.value = AppUsageContent.NotGranted
        composeRule.onNodeWithText("Per-app data usage needs Usage Access.").assertIsDisplayed()
        composeRule.onNodeWithText("Set up").performClick()

        content.value = AppUsageContent.Error
        composeRule.onNodeWithText("Couldn't read data usage.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.onNodeWithContentDescription("Refresh").performClick()

        assertEquals(1, setUp)
        assertEquals(2, refreshes)
    }

    @Test
    fun rangeSelectorReportsTheChoice() {
        val selected = mutableListOf<UsageRange>()
        appUsage(AppUsageContent.Loading, onRange = { selected += it })

        composeRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
        composeRule.onNodeWithText("Last 24 hours").performClick()

        assertEquals(listOf(UsageRange.LAST_24_HOURS), selected)
    }

    private fun rationale(showRestrictedHelp: Boolean, events: MutableList<String> = mutableListOf()) {
        composeRule.setContent {
            NetMeterTheme {
                UsageAccessRationaleScreen(
                    showRestrictedHelp = showRestrictedHelp,
                    onNavigateUp = { events += "up" },
                    onContinue = { events += "continue" },
                    onNotNow = { events += "notNow" },
                    onOpenAppInfo = { events += "appInfo" },
                )
            }
        }
    }

    /** Body texts are inside the scroll container; the title is in the top app bar, outside it. */
    private fun assertRationaleBody(text: String) {
        composeRule.onNodeWithTag(TrafficTestTags.RATIONALE).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun rationaleShowsTheApprovedCopyAndReportsChoices() {
        val events = mutableListOf<String>()
        rationale(showRestrictedHelp = false, events = events)

        composeRule.onNodeWithText("Allow Usage Access?").assertIsDisplayed() // top app bar
        listOf(
            "What NetLucid will read",
            "How much data each app used on Wi-Fi and mobile data, as recorded by Android.",
            "What NetLucid won't read",
            "NetLucid reads only network data usage. It does not read which apps you open or when.",
            "What is stored",
            "A daily total per app, on this phone only, for as long as you choose (90 days by default). You can " +
                "delete it at any time in Settings.",
            "Where it goes",
            "Nowhere. NetLucid has no internet access. Only you can take it off the phone, by exporting it as a file " +
                "you save.",
            "How to turn it off",
            "Android Settings › Apps › Special access › Usage access › NetLucid. NetLucid keeps working without " +
                "it, with live rates for the whole device.",
            "Not now", "Continue",
        ).forEach(::assertRationaleBody)

        composeRule.onNodeWithTag(TrafficTestTags.NOT_NOW).performClick()
        composeRule.onNodeWithTag(TrafficTestTags.CONTINUE).performClick()
        assertEquals(listOf("notNow", "continue"), events)
    }

    /** Change request 2026-10-06: the restricted-settings help is not shown by default. */
    @Test
    fun restrictedSettingsHelpIsHiddenByDefault() {
        rationale(showRestrictedHelp = false)

        composeRule.onNodeWithText("Couldn't turn on Usage Access?").assertDoesNotExist()
        composeRule.onNodeWithText("Open App info").assertDoesNotExist()
        composeRule.onNode(hasText("Allow restricted settings", substring = true)).assertDoesNotExist()
    }

    /** After a failed attempt the help is shown, calm and factual, with "Open App info". */
    @Test
    fun restrictedSettingsHelpAfterAFailedAttempt() {
        val events = mutableListOf<String>()
        rationale(showRestrictedHelp = true, events = events)

        listOf(
            "Couldn't turn on Usage Access?",
            "Android may restrict this setting for apps installed outside an app store. If Android said the " +
                "setting is restricted, open NetLucid's App info, tap ⋮ (More), choose Allow restricted settings, " +
                "and try again.",
            "Open App info",
        ).forEach(::assertRationaleBody)
        composeRule.onNodeWithText("Open App info").performClick()

        assertEquals(listOf("appInfo"), events)
    }

    /** UI-SCR-011: "Continue" and "Not now" have equal visual weight: the same laid-out size. */
    @Test
    fun continueAndNotNowHaveTheSameSize() {
        rationale(showRestrictedHelp = false)
        composeRule.onNodeWithTag(TrafficTestTags.RATIONALE).performScrollToNode(hasText("Continue"))

        val continueSize = composeRule.onNodeWithTag(TrafficTestTags.CONTINUE).fetchSemanticsNode().layoutInfo
        val notNowSize = composeRule.onNodeWithTag(TrafficTestTags.NOT_NOW).fetchSemanticsNode().layoutInfo
        assertEquals(notNowSize.width, continueSize.width)
        assertEquals(notNowSize.height, continueSize.height)
    }
}
