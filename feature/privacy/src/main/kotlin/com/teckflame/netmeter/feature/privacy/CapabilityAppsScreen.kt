package com.teckflame.netmeter.feature.privacy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar

/**
 * Stateless list of the apps allowed one capability (UI-SCR-040): what the list shows, the button to Android's page
 * for it (when Android has one), the user-installed apps, then the collapsed "Pre-installed apps ({n})". Each app
 * opens its App Security detail (UI-SCR-030). NetMeter changes nothing itself.
 */
@Composable
internal fun CapabilityAppsScreen(
    uiState: CapabilityAppsUiState,
    capability: Capability,
    actions: CapabilityAppsActions,
    modifier: Modifier = Modifier,
    lookups: PrivacyLookups = PrivacyLookups.None,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(capability.nameRes()),
                onNavigateUp = actions.onNavigateUp,
                actions = { CheckAgainButton(actions.onCheckAgain) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .testTag(PrivacyTestTags.APPS),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "about") {
                    Text(text = stringResource(capability.aboutRes()), style = MaterialTheme.typography.bodyLarge)
                }
                capability.openRes()?.let { label ->
                    item(key = "settings") {
                        OutlinedButton(onClick = actions.onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                            Text(text = stringResource(label))
                        }
                    }
                }
                when (val content = uiState.content) {
                    ScanContent.Loading -> item(key = "loading") { Loading() }

                    ScanContent.Error -> item(key = "error") { CheckFailed(actions.onCheckAgain) }

                    is ScanContent.Result -> {
                        if (content.progress.checking) item(key = "checking") { CheckingBanner() }
                        if (content.progress.failed) item(key = "failed") { CheckFailed(actions.onCheckAgain) }
                        apps(content.value, uiState.preinstalledExpanded, actions, lookups)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.apps(
    apps: CapabilityApps,
    preinstalledExpanded: Boolean,
    actions: CapabilityAppsActions,
    lookups: PrivacyLookups,
) {
    if (!apps.readable) {
        item(key = "notAvailable") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.feature_privacy_not_available), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.feature_privacy_not_available_why))
            }
        }
        return
    }
    if (apps.all.isEmpty()) {
        item(key = "none") {
            Text(stringResource(R.string.feature_privacy_no_apps), style = MaterialTheme.typography.bodyLarge)
        }
    }
    items(apps.apps, key = { "app:${it.packageName}" }) { app ->
        AppItem(app, lookups) { actions.onOpenApp(app.packageName) }
    }
    if (apps.preinstalled.isNotEmpty()) {
        item(key = "preinstalled") {
            ExpandableHeading(
                text = stringResource(R.string.feature_privacy_preinstalled_section, apps.preinstalled.size),
                expanded = preinstalledExpanded,
                onToggle = actions.onTogglePreinstalled,
            )
        }
        if (preinstalledExpanded) {
            items(apps.preinstalled, key = { "pre:${it.packageName}" }) { app ->
                AppItem(app, lookups) { actions.onOpenApp(app.packageName) }
            }
        }
    }
}

/** One app: icon, name, and "Location in the background" where it applies; one button for TalkBack. */
@Composable
private fun AppItem(app: CapabilityApp, lookups: PrivacyLookups, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName, lookups)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = appName(app.packageName, lookups), style = MaterialTheme.typography.titleMedium)
            if (app.inBackground) {
                Text(
                    text = stringResource(R.string.feature_privacy_permission_background_location),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
