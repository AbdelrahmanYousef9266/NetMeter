package com.teckflame.netmeter.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Test tag of [EmptyState]'s text block. */
const val EMPTY_STATE_TEXT_TAG: String = "emptyStateText"

/** [EmptyState]'s optional action. */
data class EmptyStateAction(val label: String, val onClick: () -> Unit)

/**
 * V0.96 UX-17: an empty or error state ("No network connection.", "Not connected to Wi-Fi.", "Couldn't load the
 * dashboard."): an icon, the text, and an optional action.
 *
 * - [icon] is the **area's own icon** in a neutral colour (`onSurfaceVariant`, C28), never a status icon such as
 *   `wifi_off` or a warning sign (Design Principles 11). Decorative.
 * - [title] and [body] are one TalkBack item, a heading, announced once.
 * - [action] is a [PrimaryButton] (the state's main step, UX-13), 48 dp.
 */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    action: EmptyStateAction? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Column(
            modifier = Modifier
                .testTag(EMPTY_STATE_TEXT_TAG)
                .semantics(mergeDescendants = true) { heading() },
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            body?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
        }
        action?.let { PrimaryButton(it.label, onClick = it.onClick) }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyStatePreview() {
    NetMeterTheme {
        Surface {
            EmptyState(
                icon = NetMeterIcons.Network,
                title = "No network connection.",
                body = "Airplane mode is on.",
                action = EmptyStateAction("Open Wi-Fi settings") {},
            )
        }
    }
}
