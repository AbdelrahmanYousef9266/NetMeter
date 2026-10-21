package com.teckflame.netmeter.feature.privacy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.findingui.app.learningStatus
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.names
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.view
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V05-013 (UI-SCR-040; FR-PRIVACY-001, -002; OD-054): the header, "What NetLucid checks" with exactly its four
 * lines, both groups with counts, an unreadable row that says why and opens nothing, capability lists (what the list
 * shows, Android's settings page, the pre-installed section, location in the background), an overlay allowed through
 * "default" listed as allowed, "turned on" and never "running"; 48 dp targets, 200% font, dark theme, headings.
 * No rendered text contains a banned word (gate 14 checks the strings themselves).
 */
@RunWith(AndroidJUnit4::class)
class PrivacyScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var opened: String? = null

    private fun setContent(fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(darkTheme = darkTheme, dynamicColor = false) { content() }
            }
        }
    }

    private fun overview(state: PrivacyUiState = PrivacyUiState(result(view.toOverview(36))), fontScale: Float = 1f) {
        setContent(fontScale) {
            PrivacyScreen(state, {}, {}, {}, onOpenCapability = { opened = it })
        }
    }

    private fun <T> result(value: T) = ScanContent.Result(value, ScanProgress())

    private fun apps(capability: Capability, expanded: Boolean = false, darkTheme: Boolean = false) {
        setContent(darkTheme = darkTheme) {
            CapabilityAppsScreen(
                uiState = CapabilityAppsUiState(result(view.appsOf(capability)), expanded),
                capability = capability,
                actions = CapabilityAppsActions(
                    onOpenSettings = { opened = "settings" },
                    onOpenApp = { opened = it },
                ),
                lookups = names,
            )
        }
    }

    private fun scrollList(text: String) {
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasText(text, substring = true))
    }

    private fun assertNoBannedWords() {
        val texts = composeRule.onAllNodes(hasAnyAncestor(isRoot()) or isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        texts.forEach { text ->
            assertTrue("Banned word in \"$text\"", !BANNED.containsMatchIn(text))
            assertTrue("\"running\" in \"$text\"", !text.contains("running", ignoreCase = true))
        }
    }

    private fun assertPlacedClickableSizes() {
        composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.layoutInfo.isAttached }
            .forEach { node ->
                val size = "${node.widthDp()} x ${node.heightDp()}"
                assertTrue("${node.label()} is $size", node.widthDp() >= MIN && node.heightDp() >= MIN)
            }
    }

    private fun SemanticsNode.widthDp(): Dp = with(composeRule.density) { layoutInfo.width.toDp() }

    private fun SemanticsNode.heightDp(): Dp = with(composeRule.density) { layoutInfo.height.toDp() }

    private fun SemanticsNode.label(): String = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: "unlabelled"

    @Test
    fun loadingShowsTheHeaderTheCardAndCheckingYourApps() {
        overview(PrivacyUiState())

        composeRule.onNodeWithText("Privacy Monitor").assertIsDisplayed()
        composeRule.onNodeWithText(HEADER).assertIsDisplayed()
        composeRule.onNodeWithText("What NetLucid checks").assertIsDisplayed()
        scrollList("Checking your apps…")
        composeRule.onNodeWithText("Checking your apps…").assertIsDisplayed()
    }

    @Test
    fun headerAndTheFourLimitLines() {
        overview()

        composeRule.onNodeWithText(HEADER).assertIsDisplayed()
        composeRule.onNodeWithText(DASHBOARD_HINT).assertIsDisplayed()
        val inCard = composeRule
            .onAllNodes(hasAnyAncestor(hasTestTag(PrivacyTestTags.LIMITS)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }
            .distinct()
        assertEquals(listOf("What NetLucid checks") + LIMITS, inCard)
        assertNoBannedWords()
    }

    @Test
    fun groupsWithCountsAndAnUnreadableRow() {
        overview()

        scrollList("Special access")
        composeRule.onNode(hasText("Special access") and isHeading()).assertIsDisplayed()
        val accessibility = PrivacyTestTags.row(Capability.Special(SpecialAccess.ACCESSIBILITY).key)
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasTestTag(accessibility))
        composeRule.onNode(hasTestTag(accessibility) and hasText("Accessibility") and hasText("2 apps"))
            .assertIsDisplayed()
        val overlay = PrivacyTestTags.row(Capability.Special(SpecialAccess.OVERLAY).key)
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasTestTag(overlay))
        composeRule.onNode(hasTestTag(overlay) and hasText("1 app")).assertIsDisplayed()

        val install = PrivacyTestTags.row(Capability.Special(SpecialAccess.INSTALL_UNKNOWN_APPS).key)
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasTestTag(install))
        composeRule.onNodeWithTag(install, useUnmergedTree = true).assertHasNoClickAction()
        composeRule.onNodeWithText("Not available on this device").assertIsDisplayed()
        composeRule.onNodeWithText("Android doesn't let NetLucid read this setting on this phone.").assertIsDisplayed()

        scrollList("Permissions")
        composeRule.onNode(hasText("Permissions") and isHeading()).assertIsDisplayed()
        val camera = PrivacyTestTags.row(Capability.Permission(PermissionGroup.CAMERA).key)
        composeRule.onNodeWithTag(PrivacyTestTags.LIST).performScrollToNode(hasTestTag(camera))
        composeRule.onNodeWithTag(camera).performClick()
        assertEquals("permission:CAMERA", opened)
        assertNoBannedWords()
    }

    /** V0.9 step 8 (RISK-068, TC-V09-010): the learning line next to the correlation status, read by TalkBack. */
    @Test
    fun theLearningLineSaysHowManyAppsAreStillLearning() {
        val overview = view.toOverview(36).copy(learningStatus = learningStatus(3))
        overview(PrivacyUiState(result(overview)))
        composeRule.onNodeWithTag(PrivacyTestTags.LEARNING_STATUS)
            .assertTextEquals(
                "NetLucid is still learning how much data 3 apps usually send in the background (needs 14 days " +
                    "of history).",
            )
    }

    @Test
    fun noLearningLineWhenNoAppIsLearning() {
        overview()
        composeRule.onNodeWithTag(PrivacyTestTags.LEARNING_STATUS).assertDoesNotExist()
    }

    @Test
    fun errorAndTryAgain() {
        var tries = 0
        setContent { PrivacyScreen(PrivacyUiState(ScanContent.Error), {}, { tries++ }, {}, {}) }

        scrollList("Couldn't check your apps.")
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.onNodeWithContentDescription("Check again").performClick()
        assertEquals(2, tries)
    }

    @Test
    fun accessibilityListIsTurnedOnWithItsSettingsPageAndPreInstalledSection() {
        apps(Capability.Special(SpecialAccess.ACCESSIBILITY))

        composeRule.onNodeWithText("Apps with an accessibility service turned on in Settings.").assertIsDisplayed()
        composeRule.onNodeWithText("Name of com.example.reader").assertIsDisplayed()
        composeRule.onNodeWithText("Pre-installed apps (1)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Name of com.example.system").assertCountEquals(0)
        assertNoBannedWords()
        assertPlacedClickableSizes()

        composeRule.onNodeWithText("Open Accessibility settings").performClick()
        assertEquals("settings", opened)
        composeRule.onNodeWithText("Name of com.example.reader").performClick()
        assertEquals("com.example.reader", opened)
    }

    @Test
    fun expandedPreInstalledSectionListsItsApps() {
        apps(Capability.Permission(PermissionGroup.CAMERA), expanded = true)

        composeRule.onNodeWithText("Apps allowed this permission. Open an app to find its App info.")
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("Open", substring = true).assertCountEquals(1) // only the text above
        composeRule.onNodeWithText("Name of com.example.system").assertIsDisplayed()
    }

    @Test
    fun overlayAllowedThroughDefaultIsListedAsAllowed() {
        apps(Capability.Special(SpecialAccess.OVERLAY))

        composeRule.onNodeWithText("Apps allowed to display over other apps.").assertIsDisplayed()
        composeRule.onNodeWithText("Name of com.example.reader").assertIsDisplayed()
        composeRule.onAllNodesWithText("Not available", substring = true).assertCountEquals(0)
    }

    @Test
    fun locationListNotesLocationInTheBackground() {
        apps(Capability.Permission(PermissionGroup.LOCATION))

        composeRule.onNode(hasText("Name of com.example.reader") and hasText("Location in the background"))
            .assertIsDisplayed()
    }

    @Test
    fun deviceAdminHasNoSettingsPageAndSaysWhenNoAppHasIt() {
        apps(Capability.Special(SpecialAccess.DEVICE_ADMIN), darkTheme = true)

        composeRule.onNodeWithText("NetLucid found no apps with this access.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Open Device", substring = true).assertCountEquals(0)
        assertPlacedClickableSizes()
    }

    @Test
    fun unreadableCapabilityListSaysWhy() {
        apps(Capability.Special(SpecialAccess.INSTALL_UNKNOWN_APPS))

        composeRule.onNodeWithText("Not available on this device").assertIsDisplayed()
        composeRule.onAllNodesWithText("Name of", substring = true).assertCountEquals(0)
    }

    @Test
    fun twiceTheFontSizeKeepsTargetsAndText() {
        overview(fontScale = 2f)

        val stops =
            listOf("What NetLucid checks", "Special access", "Unrestricted battery use", "Permissions", "Calendar")
        stops.forEach {
            scrollList(it)
            assertPlacedClickableSizes()
        }
        scrollList("Android's own core components aren't listed.")
        composeRule.onNodeWithText("Android's own core components aren't listed.").assertIsDisplayed()
    }

    @Test
    fun darkThemeAndTheLimitsHeadingForTalkBack() {
        setContent(darkTheme = true) {
            PrivacyScreen(PrivacyUiState(result(view.toOverview(36)), limitsExpanded = false), {}, {}, {}, {})
        }

        val limits = composeRule.onNode(hasText("What NetLucid checks") and isHeading()).fetchSemanticsNode()
        assertEquals("Collapsed", limits.config.getOrNull(SemanticsProperties.StateDescription))
        LIMITS.forEach { composeRule.onAllNodesWithText(it).assertCountEquals(0) }
        assertPlacedClickableSizes()
    }

    private companion object {
        val MIN = 48.dp
        const val HEADER =
            "These apps are allowed to use these features. Being allowed doesn't mean an app is using them."
        const val DASHBOARD_HINT = "To see which apps actually used the camera, microphone, or location, open " +
            "Android's Privacy dashboard in Settings."
        val LIMITS = listOf(
            "Apps in Secure Folder or a work profile aren't checked.",
            "Without access to the full list of apps, NetLucid can't see some apps that have no icon in your app " +
                "list. Apps that offer accessibility, notification access, device admin, or VPN services are checked " +
                "even when they have no icon.",
            "No findings doesn't mean nothing is wrong. NetLucid can only check what Android lets it see.",
            "Android's own core components aren't listed.",
        )

        /** The plan's banned words (§4.3); gate 14 holds the complete list of forms. */
        val BANNED = Regex(
            "\\b(virus|malware|spyware|stalkerware|infected|hacked|hacker|spying|threat|dangerous|danger|attack|" +
                "compromised|protected)\\b|\\bis (safe|secure)\\b",
            RegexOption.IGNORE_CASE,
        )
    }
}
