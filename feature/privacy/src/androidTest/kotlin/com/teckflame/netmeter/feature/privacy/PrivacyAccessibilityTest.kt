package com.teckflame.netmeter.feature.privacy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.component.CHECK_STATUS_TAG
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.view
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V095-004 (V0.95 step 5; NFR-A11Y-001; WCAG 1.3.1, 4.1.3): Privacy Monitor's title is a heading; a capability
 * Android doesn't let NetMeter read is one TalkBack item, not three; the check's status is one polite live region,
 * kept from the first frame, whose text changes once per change of the check (so TalkBack announces it once).
 */
@RunWith(AndroidJUnit4::class)
class PrivacyAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun overview(content: () -> ScanContent<PrivacyOverview>) {
        composeRule.setContent {
            NetMeterTheme {
                PrivacyScreen(PrivacyUiState(content()), {}, {}, {}, {})
            }
        }
    }

    private fun status(): SemanticsNode = composeRule.onNodeWithTag(CHECK_STATUS_TAG, useUnmergedTree = true)
        .fetchSemanticsNode()

    private fun SemanticsNode.text(): String = config[SemanticsProperties.Text].joinToString { it.text }

    @Test
    fun theTitleIsAHeadingAndAnUnreadableRowIsOneItem() {
        overview { ScanContent.Result(view.toOverview(36), ScanProgress()) }

        composeRule.onNode(hasText("Privacy Monitor") and isHeading()).assertIsDisplayed()
        val install = PrivacyTestTags.row(Capability.Special(SpecialAccess.INSTALL_UNKNOWN_APPS).key)
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasTestTag(install))
        composeRule.onNode(
            hasTestTag(install) and
                hasText("Install unknown apps") and
                hasText("Not available on this device") and
                hasText("Android doesn't let NetLucid read this setting on this phone."),
        ).assertIsDisplayed()
    }

    @Test
    fun theCheckStatusIsOnePoliteLiveRegionThatChangesOncePerChange() {
        var content: ScanContent<PrivacyOverview> by mutableStateOf(ScanContent.Loading)
        overview { content }

        val first = status()
        assertEquals(LiveRegionMode.Polite, first.config.getOrNull(SemanticsProperties.LiveRegion))
        assertEquals("Checking your apps…", first.text())

        content = ScanContent.Result(view.toOverview(36), ScanProgress())
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        // V0.96 UX-09 (L-05): "Checked {time}" in the device's time format.
        assertTrue(status().text(), status().text().startsWith("Checked "))

        content = ScanContent.Result(view.toOverview(36), ScanProgress(checking = true))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Checking your apps…", status().text())

        content = ScanContent.Result(view.toOverview(36), ScanProgress(failed = true))
        composeRule.waitForIdle()
        assertEquals(first.id, status().id)
        assertEquals("Couldn't check your apps.", status().text())
        assertEquals(LiveRegionMode.Polite, status().config.getOrNull(SemanticsProperties.LiveRegion))
    }
}
