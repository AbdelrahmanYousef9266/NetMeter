package com.teckflame.netmeter.feature.dashboard.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NavigationRow
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.feature.dashboard.R

/**
 * Dashboard privacy statement (FR-DASH-004). Wording must stay accurate for the installed version. V0.96 UX-07: shown
 * in full on the first launch (and after Delete all data); then [PrivacyRow].
 */
@Composable
internal fun PrivacyBanner(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // V0.96 UX-03: "on this device", not a padlock (RISK-011).
            Icon(painter = painterResource(NetMeterIcons.ThisDevice), contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.feature_dashboard_privacy_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.feature_dashboard_privacy_banner_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * V0.96 UX-07: the privacy statement as one row after the first launch: "All data stays on this device" with the
 * phone icon (UX-03), opening About & Privacy; TalkBack says "Open About & Privacy" (L-04). FR-DASH-004 stays met: the
 * statement is on the dashboard, and the full text is one tap away.
 */
@Composable
internal fun PrivacyRow(onOpenAboutPrivacy: () -> Unit, modifier: Modifier = Modifier) {
    NavigationRow(
        title = stringResource(R.string.feature_dashboard_privacy_banner_title),
        onClick = onOpenAboutPrivacy,
        leadingIcon = NetMeterIcons.ThisDevice,
        horizontalPadding = 0.dp,
        onClickLabel = stringResource(R.string.feature_dashboard_privacy_row_action),
        modifier = modifier,
    )
}

@Preview
@Composable
private fun PrivacyBannerPreview() {
    NetMeterTheme {
        PrivacyBanner()
    }
}
