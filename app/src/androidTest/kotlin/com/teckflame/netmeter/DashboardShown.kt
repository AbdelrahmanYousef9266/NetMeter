package com.teckflame.netmeter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags

/** The dashboard privacy banner's title (UI-SCR-001, FR-DASH-004). */
internal const val BANNER_TITLE = "All data stays on this device"
private const val WAIT_MILLIS = 10_000L

/**
 * Asserts that the dashboard's privacy banner (its first list item) is displayed. The dashboard is the start screen,
 * and on a slow emulator its first frame comes late: on the API 33 manual run of 2026-10-10, `MainActivity` was
 * "Displayed" only 2 s before the assertion, after a 1.3 s frame and a 0.9 s garbage collection, and
 * `NavigationTest.navigatesForwardAndBack` found the banner before the window was shown ("is not displayed").
 * So: wait for the list, scroll the banner into view, wait until it is displayed, then assert it as before.
 */
internal fun ComposeTestRule.assertDashboardBannerDisplayed() {
    waitUntil(timeoutMillis = WAIT_MILLIS) {
        onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
    }
    onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasText(BANNER_TITLE))
    waitUntil(timeoutMillis = WAIT_MILLIS) {
        runCatching { onNodeWithText(BANNER_TITLE).assertIsDisplayed() }.isSuccess
    }
    onNodeWithText(BANNER_TITLE).assertIsDisplayed()
}
