package com.teckflame.netmeter.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V04-012 (UI-SCR-023, UI/UX spec §3c): Data management with the approved copy, the period choice, both
 * confirmations, and the result messages. TC-V04-009 (UI part): delete all only through its dialog.
 */
@RunWith(AndroidJUnit4::class)
class DataManagementScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(uiState: DataManagementUiState, actions: DataManagementActions = DataManagementActions()) {
        composeRule.setContent {
            NetMeterTheme(dynamicColor = false) { DataManagementScreen(uiState = uiState, actions = actions) }
        }
    }

    private fun scrollTo(text: String) {
        composeRule.onNodeWithTag(DATA_MANAGEMENT_LIST_TAG).performScrollToNode(hasText(text))
    }

    private fun dialogButton(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    /** The "Delete all data" button (the section heading has the same text). */
    private fun deleteAllButton() = composeRule.onNode(hasText("Delete all data") and hasClickAction())

    private fun scrollToDeleteAllButton() {
        composeRule.onNodeWithTag(DATA_MANAGEMENT_LIST_TAG)
            .performScrollToNode(hasText("Delete all data") and hasClickAction())
    }

    @Test
    fun showsTheApprovedCopyAndTheStoredPeriod() {
        show(DataManagementUiState(retention = RetentionPeriod.DAYS_90))

        composeRule.onNodeWithText("Data management").assertIsDisplayed()
        composeRule.onNodeWithText("Keep usage history for").assertIsDisplayed()
        composeRule.onNodeWithText("90 days").assertIsSelected()
        listOf("30 days", "1 year").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText(
            "Android keeps about 90 days of records. History fills without gaps only if you open NetLucid at least " +
                "once in that time.",
        ).assertIsDisplayed()
        scrollTo("Older days are removed when NetLucid is next opened.")
        composeRule.onNodeWithText("Older days are removed when NetLucid is next opened.").assertIsDisplayed()
        val deleteAllText =
            "Deletes your stored usage history, your reviewed or dismissed findings, what NetLucid learned about " +
                "your apps, and when findings were first shown, and resets your settings. Only the date of the " +
                "deletion is kept, so deleted days aren't copied back."
        scrollTo(deleteAllText)
        composeRule.onNodeWithText(deleteAllText).assertIsDisplayed()
    }

    @Test
    fun choosingAPeriodReportsIt() {
        val chosen = mutableListOf<RetentionPeriod>()
        show(
            DataManagementUiState(retention = RetentionPeriod.DAYS_90),
            DataManagementActions(onRetentionSelected = { chosen += it }),
        )

        composeRule.onNodeWithText("1 year").performClick()
        composeRule.onNodeWithText("30 days").performClick()

        assertEquals(listOf(RetentionPeriod.DAYS_365, RetentionPeriod.DAYS_30), chosen)
    }

    @Test
    fun periodsAreDisabledUntilTheSettingIsRead() {
        show(DataManagementUiState(retention = null))

        composeRule.onNodeWithText("30 days").assertIsNotEnabled()
    }

    @Test
    fun shorterPeriodConfirmation() {
        var confirmed = 0
        var dismissed = 0
        show(
            DataManagementUiState(retention = RetentionPeriod.DAYS_90, pendingRetention = RetentionPeriod.DAYS_30),
            DataManagementActions(onRetentionConfirmed = { confirmed++ }, onRetentionDismissed = { dismissed++ }),
        )

        composeRule.onNodeWithText("Keep history for 30 days?").assertIsDisplayed()
        composeRule.onNodeWithText("Days older than 30 days will be deleted now.").assertIsDisplayed()
        dialogButton("Cancel").performClick()
        dialogButton("Delete older days").performClick()
        assertEquals(1, dismissed)
        assertEquals(1, confirmed)
    }

    @Test
    fun deleteAllOpensItsDialog() {
        var requested = 0
        show(
            DataManagementUiState(retention = RetentionPeriod.DAYS_90),
            DataManagementActions(onDeleteAll = { requested++ }),
        )

        scrollToDeleteAllButton()
        deleteAllButton().performClick()

        assertEquals(1, requested)
    }

    @Test
    fun deleteAllConfirmation() {
        var confirmed = 0
        var dismissed = 0
        show(
            DataManagementUiState(retention = RetentionPeriod.DAYS_90, confirmingDeleteAll = true),
            DataManagementActions(onDeleteAllConfirmed = { confirmed++ }, onDeleteAllDismissed = { dismissed++ }),
        )

        composeRule.onNodeWithText("Delete all NetLucid data?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "This deletes your stored usage history, the findings you marked as reviewed or dismissed, and what " +
                "NetLucid learned about your apps, and resets your settings. History starts again from now. " +
                "Android keeps its own usage records, which NetLucid can't delete.",
        ).assertIsDisplayed()
        dialogButton("Cancel").performClick()
        dialogButton("Delete").performClick()
        assertEquals(1, dismissed)
        assertEquals(1, confirmed)
    }

    @Test
    fun deletedMessageIsShownOnce() {
        var shown = 0
        show(
            DataManagementUiState(retention = RetentionPeriod.DAYS_90, message = DataMessage.DELETED),
            DataManagementActions(onMessageShown = { shown++ }),
        )

        composeRule.onNodeWithText("All NetLucid data deleted.").assertIsDisplayed()
        assertEquals(1, shown)
    }

    @Test
    fun deleteAllIsDisabledWhileWorking() {
        show(DataManagementUiState(retention = RetentionPeriod.DAYS_90, working = true))

        scrollToDeleteAllButton()
        deleteAllButton().assertIsNotEnabled()
    }
}
