package com.teckflame.netmeter.core.findingui.app

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.teckflame.netmeter.core.designsystem.component.DestructiveTextButton
import com.teckflame.netmeter.core.designsystem.component.InlineTextButton
import com.teckflame.netmeter.core.findingui.R

/*
 * V0.9 step 8 (FR-BASELINE-002, -004; RISK-068): the baseline's learning status and "Reset what NetMeter learned",
 * shared by App Security and Security Alerts. Words from the V0.9 Plan section 7 drafts, reworded in step 9 (the
 * V0.9 language review, docs/05-design/v0.9-language-review.md).
 */

/** The learning line for one app (App Security): "NetMeter is still learning how much data {app} usually sends …". */
fun learningText(): UiText = res(R.string.core_findingui_status_learning, TextArg.AppName)

/**
 * The status line of Privacy Monitor and Security Alerts while [count] apps are learning (next to the correlation
 * status), or null when none is.
 */
fun learningStatus(count: Int): UiPlural? =
    if (count > 0) UiPlural(R.plurals.core_findingui_status_learning_count, count) else null

/**
 * The confirmation before "Reset what NetMeter learned" for [appName] (FR-BASELINE-004): the title "Reset what
 * NetMeter learned?" (a heading, V0.95 step 8), the plan's text, "Cancel", and "Reset what NetMeter learned",
 * equal-size text buttons at least 48 dp high (as Data management's dialogs). Dismissing cancels.
 */
@Composable
fun ResetBaselineDialog(appName: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        // V0.95 step 8 (L-01): a title, a heading, as the app's other confirmations.
        title = {
            Text(
                text = stringResource(R.string.core_findingui_reset_baseline_title),
                modifier = Modifier.semantics { heading() },
            )
        },
        // V0.95 step 5 (NFR-A11Y-002): the message scrolls when it doesn't fit (200 % font, largest display size).
        text = {
            Text(
                text = stringResource(R.string.feature_appsecurity_reset_baseline_confirm, appName),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        dismissButton = { InlineTextButton(stringResource(R.string.core_findingui_cancel), onClick = onCancel) },
        // V0.96 UX-13, D-9: the confirm deletes what NetLucid learned, so it is in the error colour.
        confirmButton = {
            DestructiveTextButton(stringResource(R.string.feature_appsecurity_reset_baseline), onClick = onConfirm)
        },
    )
}
