package com.teckflame.netmeter.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/*
 * The button rule (V0.96 UI Polish Review UX-13, D-9):
 * - [PrimaryButton] (filled): the screen's main step, at most one per screen.
 * - [SecondaryButton] (outlined): other actions on the screen.
 * - [InlineTextButton] (text): inline links and dialog buttons.
 * - [DestructiveOutlinedButton] (outlined, error colour): a screen button that deletes stored data (Delete all data,
 *   Reset what NetLucid learned).
 * - [DestructiveTextButton] (text, error colour): a dialog's confirm that deletes stored data (Delete, Delete older
 *   days, Reset).
 * Every button is at least 48 dp tall (NFR-A11Y-004); colours come from the scheme only (contrast C05, C16–C18, C25).
 * Colour never carries the meaning alone: each button keeps its text (NFR-A11Y-005).
 */

/** Minimum touch target (NFR-A11Y-004). */
private val MinTouchTarget = 48.dp

/** The screen's main step: filled, at most one per screen (UX-13). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = MinTouchTarget), enabled = enabled) { Text(text) }
}

/** Any other action on a screen: outlined (UX-13). */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = MinTouchTarget), enabled = enabled) {
        Text(text)
    }
}

/** An inline link or a dialog button: text only (UX-13). */
@Composable
fun InlineTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = MinTouchTarget), enabled = enabled) { Text(text) }
}

/** A screen button that deletes stored data: outlined in the scheme's error colour (UX-13, D-9). */
@Composable
fun DestructiveOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val error = MaterialTheme.colorScheme.error
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
        border = if (enabled) BorderStroke(1.dp, error) else ButtonDefaults.outlinedButtonBorder(enabled = false),
    ) { Text(text) }
}

/** A dialog's confirm that deletes stored data: text in the scheme's error colour (UX-13, D-9). */
@Composable
fun DestructiveTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(text) }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ButtonsPreview() {
    NetMeterTheme {
        Surface {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Continue", onClick = {})
                SecondaryButton("Not now", onClick = {})
                InlineTextButton("Open App info", onClick = {})
                DestructiveOutlinedButton("Delete all data", onClick = {})
                DestructiveTextButton("Delete", onClick = {})
            }
        }
    }
}
