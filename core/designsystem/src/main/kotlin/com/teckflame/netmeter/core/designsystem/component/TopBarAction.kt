package com.teckflame.netmeter.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/**
 * V0.96 UX-14 (D-4): the one pattern for a top-bar action ("Check again" with [NetMeterIcons.Refresh], "Export usage
 * history" with [NetMeterIcons.Export]): an icon button whose [label] is its content description for TalkBack and its
 * tooltip on long-press (Material 3's plain tooltip, no new dependency). Material 3's icon button keeps a 48 × 48 dp
 * touch target (NFR-A11Y-004). The icon is never a shield, padlock, eye, or bell (RISK-011).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(painter = painterResource(icon), contentDescription = label)
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TopBarActionPreview() {
    NetMeterTheme {
        NetMeterTopAppBar(
            title = "Usage history",
            onNavigateUp = {},
            actions = { TopBarAction(NetMeterIcons.Export, label = "Export usage history", onClick = {}) },
        )
    }
}
