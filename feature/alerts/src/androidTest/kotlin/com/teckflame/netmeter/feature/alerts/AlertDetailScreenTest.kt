package com.teckflame.netmeter.feature.alerts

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
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.BANNED
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.NETWORK_SUBJECT
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.NS01_SUMMARY
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.R01_SUMMARY
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.UNMARKABLE
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.alerts
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.app
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.markedDay
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.names
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.network
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.reader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V07-012 (UI-SCR-060 detail; FR-ALERT-002, -003; OD-059): an app alert's detail with every section of the shared
 * finding detail (V0.96 UX-10: the evidence level and one source line per run of evidence items in "Details", collapsed
 * until opened), "Mark as reviewed" / "Dismiss" and "Undo"; a network
 * alert's detail that says why it can't be marked and offers no mark; a finding that no longer applies. Exact or
 * indexed finders only.
 */
@RunWith(AndroidJUnit4::class)
class AlertDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val all = alerts(reader)
    private val r01 = all.app("com.example.reader")
    private val ns01 = all.network()

    private fun setContent(content: AlertDetailContent, actions: AlertDetailActions = AlertDetailActions()) {
        composeRule.setContent {
            NetMeterTheme { AlertDetailScreen(content, actions, label = names) }
        }
    }

    private fun result(alert: Alert?) = AlertDetailContent.Result(alert, CheckProgress())

    private fun detailTexts(): List<String> = composeRule
        .onAllNodes(hasAnyAncestor(hasTestTag(AlertsTestTags.DETAIL)), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }

    @Test
    fun appAlertShowsEverySectionAndOneSourceLinePerRun() {
        val taken = mutableListOf<UserAction>()
        setContent(result(r01), AlertDetailActions(onAction = { taken += it }))

        composeRule.onNodeWithText("Name of com.example.reader").assertIsDisplayed()
        composeRule.onNodeWithText("Review recommended").assertIsDisplayed()
        composeRule.onNodeWithText(R01_SUMMARY).assertIsDisplayed()
        listOf("Why you're seeing this", "What NetLucid found", "What this doesn't show", "What you can do").forEach {
            composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        val level = "Based on what this app is allowed to do. NetLucid didn't observe what the app does."
        composeRule.onAllNodesWithText(level).assertCountEquals(0)
        openDetails()
        composeRule.onNodeWithText(level).performScrollTo().assertIsDisplayed()

        // R-01's evidence comes from three sources; each run of items has exactly one "From …, checked …" line.
        val sources = detailTexts().filter { it.startsWith("From ") }
        assertEquals("one source line per run: $sources", sources.distinct(), sources)
        assertTrue("at least one source line", sources.isNotEmpty())

        composeRule.onNodeWithText("Open Accessibility settings").performScrollTo().performClick()
        assertEquals(listOf(UserAction.ACCESSIBILITY_SETTINGS), taken)
        detailTexts().forEach { assertTrue("Banned word in \"$it\"", !BANNED.containsMatchIn(it)) }
    }

    /**
     * V0.96 UX-10 (L-29): "Details" is collapsed (no source line shown), a heading announced "Collapsed", then
     * "Expanded" once opened.
     */
    private fun openDetails() {
        assertTrue("no source line while collapsed", detailTexts().none { it.startsWith("From ") })
        composeRule.onNodeWithText("Details").performScrollTo()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
            .performClick()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
    }

    @Test
    fun markingAndUndoOnAnAppAlert() {
        val marks = mutableListOf<MarkStatus>()
        var undone = 0
        var shown by mutableStateOf<Alert>(r01)
        composeRule.setContent {
            NetMeterTheme {
                AlertDetailScreen(
                    content = result(shown),
                    actions = AlertDetailActions(
                        onMark = { status ->
                            marks += status
                            val finding = r01.finding.withStatus(status.findingStatus)
                            shown = r01.copy(finding = finding, markedOn = markedDay)
                        },
                        onUndo = {
                            undone++
                            shown = r01
                        },
                    ),
                    label = names,
                )
            }
        }

        composeRule.onNodeWithText("Mark as reviewed").performScrollTo().performClick()
        composeRule.onNodeWithText("You marked this as reviewed on", substring = true).performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("Mark as reviewed").assertCountEquals(0)

        composeRule.onNodeWithText("Undo").performScrollTo().performClick()
        composeRule.onNodeWithText("Dismiss").performScrollTo().performClick()
        composeRule.onNodeWithText("You marked this as dismissed on", substring = true).performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performScrollTo().performClick()
        composeRule.onNodeWithText("Mark as reviewed").performScrollTo().assertIsDisplayed()

        assertEquals(listOf(MarkStatus.REVIEWED, MarkStatus.DISMISSED), marks)
        assertEquals(2, undone)
    }

    @Test
    fun aNetworkAlertSaysWhyItCannotBeMarked() {
        val taken = mutableListOf<UserAction>()
        setContent(result(ns01), AlertDetailActions(onAction = { taken += it }))

        composeRule.onNodeWithText(NETWORK_SUBJECT).assertIsDisplayed()
        composeRule.onNodeWithText("Open Wi-Fi network").assertIsDisplayed()
        composeRule.onNodeWithText("For your information").assertIsDisplayed()
        composeRule.onNodeWithText(NS01_SUMMARY).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Most apps and websites encrypt their own traffic (HTTPS). It doesn't show that anyone on this network " +
                "is reading your traffic.",
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(UNMARKABLE).performScrollTo().assertIsDisplayed()
        listOf("Mark as reviewed", "Dismiss", "Undo").forEach { text ->
            composeRule.onAllNodesWithText(text).assertCountEquals(0)
        }

        val level = "Based on the network's settings. NetLucid doesn't look at your traffic."
        composeRule.onAllNodesWithText(level).assertCountEquals(0)
        openDetails()
        composeRule.onNodeWithText(level).performScrollTo().assertIsDisplayed()
        val sources = detailTexts().filter { it.startsWith("From ") }
        assertEquals(sources.distinct(), sources)
        assertTrue("at least one source line", sources.isNotEmpty())

        composeRule.onNodeWithText("Open Wi-Fi settings").performScrollTo().performClick()
        assertEquals(listOf(UserAction.WIFI_SETTINGS), taken)
    }

    @Test
    fun aFindingThatNoLongerApplies() {
        setContent(result(null))

        // V0.96 UX-12 (L-18): the detail's top bar says "Finding" in every state (before, this state fell back to
        // "Security Alerts" as its title).
        composeRule.onNode(hasText("Finding") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("This finding no longer applies.").assertIsDisplayed()
    }

    @Test
    fun loadingErrorAndUp() {
        var up = 0
        var checkAgain = 0
        var content by mutableStateOf<AlertDetailContent>(AlertDetailContent.Loading)
        composeRule.setContent {
            NetMeterTheme {
                AlertDetailScreen(
                    content = content,
                    actions = AlertDetailActions(onNavigateUp = { up++ }, onCheckAgain = { checkAgain++ }),
                    label = names,
                )
            }
        }

        composeRule.onNodeWithText("Checking your apps and network…").assertIsDisplayed()
        content = AlertDetailContent.Error
        composeRule.onNodeWithText("Couldn't check your apps.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        assertEquals(1, checkAgain)
        assertEquals(1, up)
    }
}
