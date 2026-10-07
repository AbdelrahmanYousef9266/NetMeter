package com.teckflame.netmeter.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Stateless Settings screen (UI-SCR-002). The theme follows the system. Data management from V0.4 (UI-SCR-023). */
@Composable
fun SettingsScreen(
    onNavigateUp: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDataManagement: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(title = stringResource(R.string.feature_settings_title), onNavigateUp = onNavigateUp)
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            ListItem(
                headlineContent = { Text(text = stringResource(R.string.feature_settings_data_management)) },
                supportingContent = {
                    Text(text = stringResource(R.string.feature_settings_data_management_supporting))
                },
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenDataManagement),
            )
            ListItem(
                headlineContent = { Text(text = stringResource(R.string.feature_settings_about_privacy)) },
                supportingContent = { Text(text = stringResource(R.string.feature_settings_about_privacy_supporting)) },
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenAboutPrivacy),
            )
            Text(
                text = stringResource(R.string.feature_settings_theme_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    NetMeterTheme(dynamicColor = false) {
        SettingsScreen(onNavigateUp = {}, onOpenAboutPrivacy = {})
    }
}
