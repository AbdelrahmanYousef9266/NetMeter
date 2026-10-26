package com.teckflame.netmeter.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Minimum touch target (NFR-A11Y-004). */
private val MinTouchTarget = 48.dp

/**
 * V0.96 UX-21: the one style for a row that opens another screen (Traffic's "App usage" and "Usage history", Privacy
 * Monitor's capabilities, Settings' rows, the dashboard's privacy row, About's rows): an optional [leadingIcon]
 * (decorative), the [title], an optional [supportingText], and a trailing chevron (decorative, mirrored in
 * right-to-left layouts by its drawable). 16 dp from the screen's edge, at least 48 dp tall; one TalkBack item with
 * the role Button that reads the title and the supporting text. In a list that already pads its content by 16 dp,
 * [horizontalPadding] is 0 dp, so the row's text lines up with the rest of the screen at the same 16 dp.
 * [onClickLabel] is what TalkBack says the row does ("Open About & Privacy"), when the title alone doesn't say it.
 */
@Suppress("LongParameterList") // Optional parts of one row; named at the call site.
@Composable
fun NavigationRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    horizontalPadding: Dp = 16.dp,
    onClickLabel: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let {
            Icon(
                painter = painterResource(it),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            supportingText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            painter = painterResource(NetMeterIcons.ChevronRight),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NavigationRowPreview() {
    NetMeterTheme {
        Surface {
            Column {
                NavigationRow("App usage", onClick = {}, supportingText = "Today and the last 24 hours, by app")
                NavigationRow("All data stays on this device", onClick = {}, leadingIcon = NetMeterIcons.ThisDevice)
            }
        }
    }
}
