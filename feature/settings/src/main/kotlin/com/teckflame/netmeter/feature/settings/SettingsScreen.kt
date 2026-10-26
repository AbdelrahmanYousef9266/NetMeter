package com.teckflame.netmeter.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NavigationRow
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/**
 * Stateless Settings screen (UI-SCR-002). The theme follows the system. Data management from V0.4 (UI-SCR-023).
 * V0.96: the app's header (UX-19) and the design system's navigation rows (UX-21).
 */
@Composable
fun SettingsScreen(
    versionName: String,
    versionCode: Long,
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
            AppHeader(versionName, versionCode, modifier = Modifier.padding(16.dp))
            NavigationRow(
                title = stringResource(R.string.feature_settings_data_management),
                onClick = onOpenDataManagement,
                supportingText = stringResource(R.string.feature_settings_data_management_supporting),
            )
            NavigationRow(
                title = stringResource(R.string.feature_settings_about_privacy),
                onClick = onOpenAboutPrivacy,
                supportingText = stringResource(R.string.feature_settings_about_privacy_supporting),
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
    NetMeterTheme {
        SettingsScreen(versionName = "0.96.0", versionCode = 9600, onNavigateUp = {}, onOpenAboutPrivacy = {})
    }
}
