package com.teckflame.netmeter.core.findingui.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.teckflame.netmeter.core.findingui.R

/*
 * V0.9 step 8 (FR-BASELINE-002, -004; RISK-068): the baseline's learning status and "Reset what NetMeter learned",
 * shared by App Security and Security Alerts. Words from the V0.9 Plan section 7 drafts (language review in step 9).
 */

/** "NetMeter is still learning what's usual for {app} (needs 14 days of history)." for one app (App Security). */
fun learningText(): UiText = res(R.string.core_findingui_status_learning, TextArg.AppName)

/**
 * The status line of Privacy Monitor and Security Alerts while [count] apps are learning (next to the correlation
 * status), or null when none is.
 */
fun learningStatus(count: Int): UiPlural? =
    if (count > 0) UiPlural(R.plurals.core_findingui_status_learning_count, count) else null

/**
 * The confirmation before "Reset what NetMeter learned" for [appName] (FR-BASELINE-004): the plan's text, "Cancel",
 * and "Reset what NetMeter learned", equal-size text buttons (as App Security's other dialogs). Dismissing cancels.
 */
@Composable
fun ResetBaselineDialog(appName: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        text = { Text(text = stringResource(R.string.feature_appsecurity_reset_baseline_confirm, appName)) },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(text = stringResource(R.string.core_findingui_cancel)) }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.feature_appsecurity_reset_baseline))
            }
        },
    )
}
