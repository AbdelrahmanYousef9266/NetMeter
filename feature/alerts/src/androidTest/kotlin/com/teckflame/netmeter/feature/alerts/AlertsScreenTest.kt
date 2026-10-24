package com.teckflame.netmeter.feature.alerts

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.BANNED
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.LIMITS
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.NETWORK_SUBJECT
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.NS01_SUMMARY
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.R01_SUMMARY
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.R08_SUMMARY
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.alerts
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.app
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.debug
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.homeWifi
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.marked
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.names
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.network
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.plain
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.reader
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.teckflame.netmeter.core.findingui.R as FindingR

/**
 * TC-V07-011 (UI-SCR-060, UI/UX spec §3f; FR-ALERT-001 as amended, OD-073): the sections in order, "For your
 * information" collapsed at first; every row with its label and summary; the filters; the correlation status; the
 * honest empty states; the "What NetLucid checks" card with exactly its lines. Exact or indexed finders only. No
 * rendered text contains a banned word (gate 14 checks the strings themselves).
 */
@RunWith(AndroidJUnit4::class)
class AlertsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val areas = mutableListOf<AreaFilter>()
    private val classifications = mutableListOf<ClassificationFilter>()
    private val toggled = mutableListOf<AlertSection>()
    private var checkAgain = 0

    private val actions = AlertsActions(
        onCheckAgain = { checkAgain++ },
        onAreaFilter = { areas += it },
        onClassificationFilter = { classifications += it },
        onToggleSection = { toggled += it },
        onOpenAlert = { opened += it },
    )

    private val all = alerts(reader, debug)

    private fun setContent(uiState: AlertsUiState) {
        composeRule.setContent {
            NetMeterTheme { AlertsScreen(uiState, actions, label = names) }
        }
    }

    private fun scrollTo(tag: String) {
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasTestTag(tag))
    }

    private fun scrollToText(text: String) {
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasText(text))
    }

    /** The texts of one row, in the order TalkBack reads them. */
    private fun rowTexts(findingId: String): List<String> =
        composeRule.onNodeWithTag(AlertsTestTags.row(findingId)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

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
    fun loadingSaysWhatIsChecked() {
        setContent(AlertsUiState(content = AlertsContent.Loading))

        composeRule.onNodeWithText("Security Alerts").assertIsDisplayed()
        composeRule.onNodeWithText("Checking your apps and network…").assertIsDisplayed()
        composeRule.onNodeWithText("What NetLucid checks").assertIsDisplayed()
        assertNoBannedWords()
    }

    @Test
    fun errorOffersTryAgainAndCheckAgain() {
        setContent(AlertsUiState(content = AlertsContent.Error))

        composeRule.onNodeWithText("Couldn't check your apps.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.onNodeWithContentDescription("Check again").performClick()
        assertEquals(2, checkAgain)
    }

    @Test
    fun theLimitsCardHasExactlyItsLines() {
        setContent(state(all))

        val inCard = composeRule
            .onAllNodes(hasAnyAncestor(hasTestTag(AlertsTestTags.LIMITS)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }
            .distinct()
        assertEquals(listOf("What NetLucid checks") + LIMITS, inCard)
    }

    @Test
    fun sectionsInOrderWithForYourInformationCollapsed() {
        setContent(state(all))

        scrollTo(AlertsTestTags.section(AlertSection.REVIEW_RECOMMENDED.name))
        composeRule.onNodeWithText("Review recommended (1)").assertIsDisplayed()
        val r01 = all.app("com.example.reader").finding.id
        scrollTo(AlertsTestTags.row(r01))
        // V0.95 step 8: app name, title, label, summary (one TalkBack item, read in this order).
        assertEquals(
            listOf("Name of com.example.reader", "Accessibility with more access", "Review recommended", R01_SUMMARY),
            rowTexts(r01),
        )

        scrollTo(AlertsTestTags.section(AlertSection.FOR_YOUR_INFORMATION.name))
        composeRule.onNodeWithText("For your information (2)").assertIsDisplayed()
        // Collapsed: neither the R-08 row nor the network row is composed.
        composeRule.onAllNodesWithText(R08_SUMMARY).assertCountEquals(0)
        composeRule.onAllNodesWithText(NS01_SUMMARY).assertCountEquals(0)

        val review = composeRule.onNodeWithTag(AlertsTestTags.section(AlertSection.REVIEW_RECOMMENDED.name))
            .fetchSemanticsNode().positionInRoot.y
        val info = composeRule.onNodeWithTag(AlertsTestTags.section(AlertSection.FOR_YOUR_INFORMATION.name))
            .fetchSemanticsNode().positionInRoot.y
        assertTrue("Review recommended comes first", review < info)

        composeRule.onNodeWithText("For your information (2)").performClick()
        assertEquals(listOf(AlertSection.FOR_YOUR_INFORMATION), toggled)
        assertNoBannedWords()
    }

    @Test
    fun everyRowShowsItsLabelAndSummary() {
        setContent(state(all, expanded = AlertSection.entries.toSet()))

        val r08 = all.app("com.example.debug").finding.id
        scrollTo(AlertsTestTags.row(r08))
        assertEquals(
            listOf("Name of com.example.debug", "Test (debuggable) version", "For your information", R08_SUMMARY),
            rowTexts(r08),
        )

        val ns01 = all.network().finding.id
        scrollTo(AlertsTestTags.row(ns01))
        assertEquals(
            listOf("Open Wi-Fi network", NETWORK_SUBJECT, "For your information", NS01_SUMMARY),
            rowTexts(ns01),
        )

        composeRule.onNodeWithTag(AlertsTestTags.row(ns01)).performClick()
        assertEquals(listOf(ns01), opened)
        assertNoBannedWords()
    }

    @Test
    fun reviewedAndDismissedFollowTheActiveSections() {
        val withMarks = alerts(reader.marked(FindingStatus.REVIEWED), debug.marked(FindingStatus.DISMISSED))
        setContent(state(withMarks, expanded = AlertSection.entries.toSet()))

        // Scrolling moves the list, so each heading is compared with the next one while both are composed.
        listOf("For your information (1)", "Reviewed (1)", "Dismissed (1)").zipWithNext().forEach { (first, second) ->
            scrollToText(first)
            scrollToText(second)
            val a = composeRule.onNodeWithText(first).fetchSemanticsNode().positionInRoot.y
            val b = composeRule.onNodeWithText(second).fetchSemanticsNode().positionInRoot.y
            assertTrue("$first before $second", a < b)
        }
        composeRule.onAllNodesWithText("Review recommended (1)").assertCountEquals(0)
    }

    @Test
    fun filtersShowTheirSelectionAndReport() {
        setContent(state(all, area = AreaFilter.NETWORK, classification = ClassificationFilter.FOR_YOUR_INFORMATION))

        // Step 12b: "All areas" and "All types" (one "All" each before).
        composeRule.onNodeWithText("All areas").assertIsNotSelected()
        composeRule.onNodeWithText("All types").assertIsNotSelected()
        composeRule.onNodeWithText("Network").assertIsSelected()
        composeRule.onNodeWithText("Apps").assertIsNotSelected()
        composeRule.onNodeWithText("For your information").assertIsSelected()
        composeRule.onNodeWithText("Review recommended").assertIsNotSelected()

        // Only the network's finding, in its section; nothing about apps (no correlation status).
        composeRule.onNodeWithText("For your information (1)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Review recommended (1)").assertCountEquals(0)
        composeRule.onAllNodes(hasTestTag(AlertsTestTags.CORRELATION_STATUS)).assertCountEquals(0)

        composeRule.onNodeWithText("Apps").performClick()
        composeRule.onNodeWithText("All types").performClick()
        composeRule.onNodeWithText("Review recommended").performClick()
        assertEquals(listOf(AreaFilter.APPS), areas)
        assertEquals(listOf(ClassificationFilter.ALL, ClassificationFilter.REVIEW_RECOMMENDED), classifications)
    }

    @Test
    fun theCorrelationStatusIsStated() {
        val result = AlertsContent.Result(
            sections = emptyList(),
            anyAlert = false,
            correlationStatus = UiText(FindingR.string.core_findingui_status_no_usage_access),
            networkChecked = true,
            progress = CheckProgress(),
        )
        setContent(AlertsUiState(content = result))

        scrollTo(AlertsTestTags.CORRELATION_STATUS)
        composeRule.onNodeWithTag(AlertsTestTags.CORRELATION_STATUS).assertIsDisplayed()
        composeRule.onNodeWithText(
            "NetLucid needs Usage Access to compare what apps can do with how much data they sent in the " +
                "background. You can allow it on the Traffic screen.",
        ).assertIsDisplayed()
    }

    @Test
    fun emptyStateSaysWhatWasCheckedNeverThatAllIsWell() {
        setContent(state(alerts(plain, network = homeWifi)))

        scrollTo(AlertsTestTags.EMPTY)
        composeRule.onNodeWithText("No findings from the checks NetLucid can perform.").assertIsDisplayed()
        composeRule.onAllNodesWithText(
            "The network check runs while this screen is open and needs a Wi-Fi connection.",
        ).assertCountEquals(0)
        assertNoBannedWords()
    }

    /** V0.7 step 11c: a partial scan shows its note and never "No findings from the checks NetLucid can perform." */
    @Test
    fun aPartialScanShowsItsNoteAndNeverNoFindings() {
        setContent(state(alerts(plain, network = homeWifi).copy(incompleteApps = 1)))

        val note = "Some apps couldn't be fully checked this time. Tap Check again."
        scrollToText(note)
        composeRule.onNodeWithText(note).assertIsDisplayed()
        composeRule.onAllNodesWithText("No findings from the checks NetLucid can perform.").assertCountEquals(0)
        assertNoBannedWords()
    }

    @Test
    fun emptyAfterFiltersSaysSo() {
        setContent(state(alerts(debug), classification = ClassificationFilter.REVIEW_RECOMMENDED))

        scrollTo(AlertsTestTags.EMPTY)
        composeRule.onNodeWithText("No findings match these filters.").assertIsDisplayed()
    }

    @Test
    fun withoutWiFiTheNetworkCheckSaysWhatItNeeds() {
        setContent(state(alerts(reader, network = null)))

        scrollToText("The network check runs while this screen is open and needs a Wi-Fi connection.")
        composeRule.onNodeWithText(
            "The network check runs while this screen is open and needs a Wi-Fi connection.",
        ).assertIsDisplayed()
    }

    @Test
    fun theLastResultStaysWhileTheChecksRun() {
        setContent(state(all, progress = CheckProgress(checking = true)))

        composeRule.onNodeWithText("Checking your apps and network…").assertIsDisplayed()
        scrollTo(AlertsTestTags.section(AlertSection.REVIEW_RECOMMENDED.name))
        composeRule.onNodeWithText("Review recommended (1)").assertIsDisplayed()
    }
}
