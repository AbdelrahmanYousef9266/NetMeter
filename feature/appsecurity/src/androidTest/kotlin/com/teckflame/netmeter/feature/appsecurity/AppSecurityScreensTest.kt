package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.debug
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.marked
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.names
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.onePerRule
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.plain
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.reader
import com.teckflame.netmeter.feature.appsecurity.AppSecurityFixtures.scan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * TC-V05-012, -014 (UI-SCR-030, -031; UI/UX spec §3d): every state with the approved copy; the "What NetLucid
 * checks" card with exactly its four lines; labels as text; accessibility "turned on"; an overlay allowed through
 * "default" with the permission shown as allowed (OD-054); every finding shows at least one action; the safety
 * note only for R-01 and R-09; marks and "Undo". No rendered text contains a banned word (gate 14 checks the
 * strings themselves).
 */
@RunWith(AndroidJUnit4::class)
class AppSecurityScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var opened: String? = null
    private var checkAgain = 0

    private fun list(state: AppSecurityListUiState, actions: AppSecurityListActions = listActions()) {
        composeRule.setContent {
            NetMeterTheme { AppSecurityListScreen(state, actions, display = names) }
        }
    }

    private fun listActions() = AppSecurityListActions(
        onCheckAgain = { checkAgain++ },
        onOpenApp = { opened = it },
        onOpenFinding = { packageName, _ -> opened = "finding:$packageName" },
    )

    private fun result(vararg apps: ScannedApp) = ScanContent.Result(scan(*apps).toSections(), ScanProgress())

    private fun scrollList(text: String) {
        composeRule.onNodeWithTag(AppSecurityTestTags.LIST).performScrollToNode(hasText(text, substring = true))
    }

    /** Every text and content description on screen, checked for the plan's banned words (§4.3). */
    private fun assertNoBannedWords() {
        val texts = composeRule.onAllNodes(hasAnyAncestor(isRoot()) or isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }
        texts.forEach { text -> assertTrue("Banned word in \"$text\"", !BANNED.containsMatchIn(text)) }
    }

    @Test
    fun loadingShowsCheckingYourApps() {
        list(AppSecurityListUiState(content = ScanContent.Loading))

        composeRule.onNodeWithText("App Security").assertIsDisplayed()
        composeRule.onNodeWithText("Checking your apps…").assertIsDisplayed()
        composeRule.onNodeWithText("What NetLucid checks").assertIsDisplayed()
        assertNoBannedWords()
    }

    @Test
    fun errorShowsTryAgain() {
        list(AppSecurityListUiState(content = ScanContent.Error))

        composeRule.onNodeWithText("Couldn't check your apps.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.onNodeWithContentDescription("Check again").performClick()
        assertEquals(2, checkAgain)
    }

    @Test
    fun theLimitsCardHasExactlyTheFourApprovedLines() {
        list(AppSecurityListUiState(content = result(plain)))

        val inCard = composeRule
            .onAllNodes(hasAnyAncestor(hasTestTag(AppSecurityTestTags.LIMITS)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }
            .distinct()
        assertEquals(listOf("What NetLucid checks") + LIMITS, inCard)
    }

    @Test
    fun theLimitsCardCollapsesToItsTitle() {
        var toggled = 0
        list(
            AppSecurityListUiState(content = result(plain), limitsExpanded = false),
            AppSecurityListActions(onToggleLimits = { toggled++ }),
        )

        composeRule.onNodeWithText("What NetLucid checks").assertIsDisplayed().performClick()
        LIMITS.forEach { composeRule.onAllNodesWithText(it).assertCountEquals(0) }
        assertEquals(1, toggled)
    }

    @Test
    fun sectionsWithLabelsAsText() {
        val dismissed = debug.marked(FindingStatus.DISMISSED)
        list(AppSecurityListUiState(content = result(reader, plain, dismissed)))

        scrollList("Review recommended (1)")
        composeRule.onNodeWithText("Review recommended (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Name of com.example.reader").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Name of com.example.reader can see what's on your screen and act for you (accessibility), and can " +
                "also read your notifications.",
        ).assertIsDisplayed()
        composeRule.onAllNodesWithText("Review recommended").assertCountEquals(1)
        scrollList("No findings (1 app)")
        composeRule.onNodeWithText("No findings (1 app)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Name of com.example.plain").assertCountEquals(0)
        scrollList("Dismissed (1)")
        composeRule.onNodeWithText("Dismissed (1)").assertIsDisplayed()
        scrollList("Reset reviewed findings")
        composeRule.onNodeWithText("Reset reviewed findings").assertIsDisplayed()
        assertNoBannedWords()

        scrollList("Review recommended (1)")
        composeRule.onNodeWithText("Name of com.example.reader").performClick()
        assertEquals("com.example.reader", opened)
    }

    @Test
    fun expandedSectionsShowTheirRowsWithPreInstalled() {
        val dismissed = debug.marked(FindingStatus.DISMISSED)
        list(
            AppSecurityListUiState(
                content = result(plain, dismissed),
                expanded = setOf(CollapsibleSection.NO_FINDINGS, CollapsibleSection.DISMISSED),
            ),
        )

        scrollList("Name of com.example.plain")
        composeRule.onNodeWithText("Pre-installed").assertIsDisplayed()
        scrollList("Name of com.example.debug")
        composeRule.onNodeWithText("Name of com.example.debug").performClick()
        assertEquals("finding:com.example.debug", opened)
    }

    @Test
    fun noFindingsAtAllAndTheLastResultWhileChecking() {
        val checking = ScanContent.Result(scan(plain).toSections(), ScanProgress(checking = true))
        list(AppSecurityListUiState(content = checking))

        composeRule.onNodeWithText("Checking your apps…").assertIsDisplayed()
        scrollList("No findings from the checks NetLucid can perform.")
        composeRule.onNodeWithText("No findings from the checks NetLucid can perform.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Reset reviewed findings").assertCountEquals(0)
    }

    /** V0.7 step 11c: a partial scan shows its note and never "No findings from the checks NetLucid can perform." */
    @Test
    fun aPartialScanShowsItsNoteAndNeverNoFindings() {
        val partial = AppScan(AppSecurityFixtures.scanTime, listOf(plain), 3, incompleteApps = 1)
        list(AppSecurityListUiState(content = ScanContent.Result(partial.toSections(), ScanProgress())))

        val note = "Some apps couldn't be fully checked this time. Tap Check again."
        scrollList(note)
        composeRule.onNodeWithText(note).assertIsDisplayed()
        composeRule.onAllNodesWithText("No findings from the checks NetLucid can perform.").assertCountEquals(0)
        assertNoBannedWords()
    }

    @Test
    fun resetDialog() {
        var confirmed = 0
        list(
            AppSecurityListUiState(content = result(debug.marked(FindingStatus.REVIEWED)), confirmingReset = true),
            AppSecurityListActions(onResetConfirmed = { confirmed++ }),
        )

        composeRule.onNodeWithText("Reset reviewed findings?").assertIsDisplayed()
        composeRule.onNodeWithText("Findings you marked as reviewed or dismissed will show again.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithText("Reset").performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun appDetail() {
        var appInfo = 0
        composeRule.setContent {
            NetMeterTheme {
                AppDetailScreen(
                    uiState = AppDetailUiState(
                        ScanContent.Result(scan(reader).detailOf(reader.app.packageName), ScanProgress()),
                    ),
                    packageName = reader.app.packageName,
                    onNavigateUp = {},
                    onCheckAgain = {},
                    onToggleSigner = {},
                    onOpenFinding = { _, id -> opened = id },
                    onOpenAppInfo = { appInfo++ },
                    display = names,
                )
            }
        }

        listOf(
            "com.example.reader",
            "Version 2.4.1",
            "Installed from a file or by another app (Name of com.google.android.packageinstaller)",
            "Signing certificate SHA-256: a1b2c3d4e5f60718…",
            "Findings",
            "Access this app has",
            "Accessibility: turned on",
            "Notification access: turned on",
            "Display over other apps: allowed",
            "Camera: allowed",
        ).forEach { composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        composeRule.onAllNodesWithText("running", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Not available on this device", substring = true).assertCountEquals(0)
        assertNoBannedWords()

        composeRule.onNodeWithText("Open app info").performScrollTo().performClick()
        assertEquals(1, appInfo)
        composeRule.onNodeWithText("Review recommended").performScrollTo().performClick()
        assertEquals(reader.findings.single().id, opened)
    }

    @Test
    fun appDetailOfAnAppNoLongerSeen() {
        composeRule.setContent {
            NetMeterTheme {
                AppDetailScreen(
                    uiState = AppDetailUiState(ScanContent.Result(null, ScanProgress())),
                    packageName = "com.example.gone",
                    onNavigateUp = {},
                    onCheckAgain = {},
                    onToggleSigner = {},
                    onOpenFinding = { _, _ -> },
                    onOpenAppInfo = {},
                )
            }
        }

        composeRule.onNodeWithText("NetLucid can no longer see this app. It may have been uninstalled.")
            .assertIsDisplayed()
    }

    private fun findingDetail(detail: FindingDetail?, actions: FindingDetailActions = FindingDetailActions()) {
        composeRule.setContent {
            NetMeterTheme {
                FindingDetailScreen(
                    uiState = FindingDetailUiState(ScanContent.Result(detail, ScanProgress())),
                    packageName = detail?.app?.app?.packageName ?: "x",
                    actions = actions,
                    display = names,
                )
            }
        }
    }

    @Test
    fun findingDetailSectionsInOrderWithTheSafetyNote() {
        val actionsTaken = mutableListOf<UserAction>()
        var mark: MarkStatus? = null
        findingDetail(
            scan(reader).findingOf(reader.app.packageName, reader.findings.single().id),
            FindingDetailActions(onAction = { actionsTaken += it }, onMark = { mark = it }),
        )

        // V0.96 UX-10: the header card first (the label as a pill, the main action), then the title (V0.95 step 8).
        // "Details" (L-29) is collapsed: the evidence level and the source line show only after it is opened.
        val level = "Based on what this app is allowed to do. NetLucid didn't observe what the app does."
        val source = "From Android accessibility settings, checked"
        listOf(level, source).forEach { composeRule.onAllNodesWithText(it, substring = true).assertCountEquals(0) }
        composeRule.onNodeWithText("Details").performScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
            .performClick()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        val ordered = listOf(
            "Review recommended",
            "Open Accessibility settings",
            "Accessibility with more access",
            "Why you're seeing this",
            "What NetLucid found",
            "Accessibility: turned on",
            "What this doesn't show",
            "Having this access doesn't show that this app misuses it. NetLucid can't see what the app does with it.",
            "Details",
            level,
            source,
            "What you can do",
            "Open Notification access settings",
            "Open app info",
            "If you think someone else installed this app to monitor you",
            "Mark as reviewed",
            "Dismiss",
        )
        ordered.forEach { composeRule.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
        val onScreen = composeRule
            .onAllNodes(hasAnyAncestor(hasTestTag(AppSecurityTestTags.FINDING_DETAIL)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
        val positions = ordered.map { text -> onScreen.indexOfFirst { it.contains(text) } }
        assertEquals("Sections in the order of UI/UX spec §3d: $positions", positions.sorted(), positions)
        assertNoBannedWords()

        composeRule.onNodeWithText("Open Accessibility settings").performScrollTo().performClick()
        composeRule.onNodeWithText("Mark as reviewed").performScrollTo().performClick()
        assertEquals(listOf(UserAction.ACCESSIBILITY_SETTINGS), actionsTaken)
        assertEquals(MarkStatus.REVIEWED, mark)
    }

    @Test
    fun everyFindingShowsAtLeastOneActionAndTheSafetyNoteOnlyForR01AndR09() {
        var detail by mutableStateOf<FindingDetail?>(null)
        composeRule.setContent {
            NetMeterTheme {
                FindingDetailScreen(
                    uiState = FindingDetailUiState(ScanContent.Result(detail, ScanProgress())),
                    packageName = detail?.app?.app?.packageName ?: "x",
                    actions = FindingDetailActions(),
                    display = names,
                )
            }
        }

        val all = onePerRule.flatMap { app -> app.findings.map { app to it } }
        val rules = all.map { it.second.ruleId }.toSet()
        assertEquals(setOf("R-01", "R-02", "R-03", "R-04", "R-05", "R-06", "R-07", "R-08", "R-09"), rules)
        all.forEach { (app, finding) ->
            detail = FindingDetail(app, finding, null, AppSecurityFixtures.scanTime)
            composeRule.waitForIdle()
            val actions = composeRule.onAllNodes(hasText("Open ", substring = true)).fetchSemanticsNodes()
            assertTrue("${finding.ruleId} shows an action", actions.isNotEmpty())
            val notes =
                composeRule.onAllNodesWithText("think about your safety", substring = true).fetchSemanticsNodes()
            assertEquals("${finding.ruleId} safety note", finding.ruleId in setOf("R-01", "R-09"), notes.isNotEmpty())
            assertNoBannedWords()
        }
    }

    /** TC-V05-006 (language review, step 15b): the reviewed R-02 and R-09 summaries. */
    @Test
    fun reviewedSummariesForR02AndR09() {
        var detail by mutableStateOf<FindingDetail?>(null)
        composeRule.setContent {
            NetMeterTheme {
                FindingDetailScreen(
                    uiState = FindingDetailUiState(ScanContent.Result(detail, ScanProgress())),
                    packageName = detail?.app?.app?.packageName ?: "x",
                    actions = FindingDetailActions(),
                    display = names,
                )
            }
        }
        val expected = mapOf(
            "R-02" to "Name of r02 can see what's on your screen and act for you. This can only be turned on in " +
                "Settings › Accessibility. Name of r02 was installed from a file or by another app.",
            "R-09" to "Name of r09 declares itself a parental control app. Apps like this are required to say so. If " +
                "you didn't install it or don't expect it on this phone, review it.",
        )
        expected.forEach { (rule, text) ->
            val app = onePerRule.first { scanned -> scanned.findings.any { it.ruleId == rule } }
            detail = FindingDetail(app, app.findings.first { it.ruleId == rule }, null, AppSecurityFixtures.scanTime)
            composeRule.waitForIdle()
            composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        composeRule.onAllNodesWithText("Google Play", substring = true).assertCountEquals(0)
    }

    @Test
    fun markedFindingShowsItsDayAndUndo() {
        var undone = 0
        val app = debug.marked(FindingStatus.DISMISSED)
        findingDetail(
            FindingDetail(app, app.findings.single(), LocalDate.of(2026, 10, 9), AppSecurityFixtures.scanTime),
            FindingDetailActions(onUndo = { undone++ }),
        )

        composeRule.onNodeWithText("You marked this as dismissed on", substring = true).performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("It shows again if the app's access or signing certificate changes.", substring = true)
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("Mark as reviewed").assertCountEquals(0)
        composeRule.onNodeWithText("Undo").performScrollTo().performClick()
        assertEquals(1, undone)
    }

    @Test
    fun findingThatNoLongerApplies() {
        findingDetail(null)

        composeRule.onNodeWithText("This finding no longer applies.").assertIsDisplayed()
    }

    private companion object {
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
