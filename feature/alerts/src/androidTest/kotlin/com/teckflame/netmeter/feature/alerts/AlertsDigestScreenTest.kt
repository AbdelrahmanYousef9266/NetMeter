package com.teckflame.netmeter.feature.alerts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.BaselineReport
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineStatus
import com.teckflame.netmeter.core.domain.model.baseline.BaselineWindow
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.checkedAt
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.debug
import com.teckflame.netmeter.feature.alerts.AlertsFixtures.names
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/**
 * V0.9 step 8 (TC-V09-010 Security Alerts; OD-096, FR-BASELINE-004, RISK-068; NFR-A11Y): the "New" label on the
 * alerts first seen since the last visit only (a word, read with the row), the learning line next to the correlation
 * status, B-01's detail with "Reset what NetLucid learned" and its confirmation; 48 dp at 200 % in the dark theme.
 */
@RunWith(AndroidJUnit4::class)
class AlertsDigestScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sync: ScannedApp = run {
        val app = InstalledApp(
            packageName = SYNC,
            uid = 10_300,
            preinstalled = false,
            installer = InstallerInfo("com.android.vending", "com.android.vending", PackageSource.UNSPECIFIED, true),
            signerDigests = listOf("a".repeat(64)),
            targetSdk = 35,
            debuggable = false,
            grantedPermissions = emptySet(),
            specialAccess = SpecialAccess.entries.associateWith { AccessState.OFF },
            monitoringTool = null,
            firstInstalled = Instant.parse("2026-01-15T09:30:00Z"),
            lastUpdated = Instant.parse("2026-09-01T09:30:00Z"),
        )
        val source = InstallSourceClassifier.classify(app)
        val window = BaselineWindow.before(checkedAt.atZone(UTC).toLocalDate(), UTC)
        val from = window.from.toEpochDay()
        val rows = (0 until window.days).map { AppDaySent(SYNC, from + it, if (it >= window.days - 2) HIGH else LOW) }
        val history = BaselineHistory.Days.of(window, rows, mapOf(SYNC to from))
        val covered = CoveredRange(from, from + window.days - 1, from)
        val assessment = TestFindingRules.baseline.assess(history, covered, emptyMap())
        val entry = AppFindings(app, source, emptyList())
        val outcome = TestFindingRules.baseline.evaluate(listOf(entry), assessment, checkedAt)
        ScannedApp(app, source, outcome.findings)
    }
    private val b01 = sync.findings.single()
    private val debugId = debug.findings.single().id
    private val alerts: SecurityAlerts = requireNotNull(
        SecurityAlerts.of(
            AppScan(
                checkedAt,
                listOf(sync, debug),
                coreComponentsLeftOut = 0,
                baseline = BaselineReport(BaselineStatus.CHECKED, 3, setOf("com.example.new"), 0, listOf(b01), 0, 0, 2),
            ),
            null,
        ),
    )

    private fun setContent(fontScale: Float = 1f, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                NetMeterTheme(darkTheme = darkTheme) { content() }
            }
        }
    }

    private fun list(newIds: Set<String>) = AlertsUiState(
        content = alerts.toResult(
            AreaFilter.ALL,
            ClassificationFilter.ALL,
            AlertSection.entries.toSet(),
            CheckProgress(),
            newIds,
        ),
    )

    @Test
    fun onlyTheNewAlertCarriesNewAndTheLearningLineShows() {
        setContent { AlertsScreen(list(setOf(b01.id)), AlertsActions(), label = names) }
        val list = composeRule.onNodeWithTag(AlertsTestTags.LIST)

        // A lazy list composes only what is on screen: scroll to each part first (smaller emulator screens).
        list.performScrollToNode(hasText(LEARNING_LINE))
        composeRule.onNodeWithText(LEARNING_LINE).assertIsDisplayed()
        list.performScrollToNode(hasTestTag(AlertsTestTags.row(b01.id)))
        composeRule.onNode(hasTestTag(AlertsTestTags.row(b01.id)) and hasText("New")).assertIsDisplayed()
        // V0.95 step 8: the row is one TalkBack item. V0.96 UX-11: "New" and the label are one row of pills under the
        // title, so it reads app name, title, "New", label, summary (the same order as every app finding row).
        val row = composeRule.onNodeWithTag(AlertsTestTags.row(b01.id)).fetchSemanticsNode()
        assertEquals(
            listOf("Name of $SYNC", "Unusual background data", "New", "For your information", SUMMARY),
            row.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text },
        )
        list.performScrollToNode(hasTestTag(AlertsTestTags.row(debugId)))
        composeRule.onNode(hasTestTag(AlertsTestTags.row(debugId)) and hasText("New")).assertDoesNotExist()
        composeRule.onNodeWithTag(AlertsTestTags.row(debugId)).assertIsDisplayed()
        assertEquals(1, newLabels())
    }

    @Test
    fun noNewAlertMeansNoLabel() {
        setContent { AlertsScreen(list(emptySet()), AlertsActions(), label = names) }
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasTestTag(AlertsTestTags.row(b01.id)))
        composeRule.onNodeWithTag(AlertsTestTags.row(b01.id)).assertIsDisplayed()
        assertEquals(0, newLabels())
    }

    /**
     * The "New" labels in the **unmerged** tree: a row is one clickable button that merges its children's semantics
     * (TalkBack reads it as one), so in the merged tree the label's own node doesn't exist; only its text is part of
     * the row (V0.9 step 8 CI, API 36). V0.96 UX-11: the label is a pill in the row of pills, found by its text.
     */
    private fun newLabels(): Int =
        composeRule.onAllNodes(hasText(NEW), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun theNewLabelAt200PercentInTheDarkTheme() {
        setContent(fontScale = 2f, darkTheme = true) {
            AlertsScreen(list(setOf(b01.id)), AlertsActions(), label = names)
        }
        composeRule.onNodeWithTag(AlertsTestTags.LIST).performScrollToNode(hasTestTag(AlertsTestTags.row(b01.id)))
        composeRule.onNode(hasText(NEW), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(AlertsTestTags.row(b01.id)).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun b01sDetailOffersResetWhichAsksFirst() {
        val actions = mutableListOf<UserAction>()
        var cancelled = 0
        var confirmed = 0
        val alert = alerts.alerts.single { it.finding.id == b01.id } as Alert.AppAlert
        setContent {
            AlertDetailScreen(
                content = AlertDetailContent.Result(alert, CheckProgress()),
                actions = AlertDetailActions(
                    onAction = { actions += it },
                    onBaselineResetCancelled = { cancelled++ },
                    onBaselineResetConfirmed = { confirmed++ },
                ),
                label = names,
                confirmingBaselineReset = true,
            )
        }
        composeRule.onNodeWithText(CONFIRM_TEXT).assertIsDisplayed()
        // V0.95 step 8 (L-01): the dialog's title, a heading.
        composeRule.onNode(hasText("Reset what NetLucid learned?") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNode(hasText(RESET) and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, cancelled)
        assertEquals(1, confirmed)
    }

    @Test
    fun b01sResetActionIsReported() {
        val actions = mutableListOf<UserAction>()
        val alert = alerts.alerts.single { it.finding.id == b01.id } as Alert.AppAlert
        setContent {
            AlertDetailScreen(
                content = AlertDetailContent.Result(alert, CheckProgress()),
                actions = AlertDetailActions(onAction = { actions += it }),
                label = names,
            )
        }
        composeRule.onNodeWithText(RESET).performScrollTo().performClick()
        assertEquals(listOf(UserAction.RESET_BASELINE), actions)
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
        const val SYNC = "com.example.sync"
        const val NEW = "New"
        const val LOW = 2_000_000L
        const val HIGH = 60_000_000L
        const val RESET = "Reset what NetLucid learned"
        const val SUMMARY = "Name of $SYNC sent much more data in the background than it usually does, on at " +
            "least 2 of the last 3 days."
        const val LEARNING_LINE = "NetLucid is still learning how much data 1 app usually sends in the background " +
            "(needs 14 days of history)."
        const val CONFIRM_TEXT = "NetLucid will start learning again, from today, how much data Name of $SYNC " +
            "usually sends in the background. For at least 14 days, it won't show when this app sends more than " +
            "usual. Your usage history isn't deleted."
    }
}
