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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.VisibleLimitsCard
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.findingui.app.resolve

/**
 * Stateless Privacy Monitor (UI-SCR-040, UI/UX spec §3d): the header (FR-PRIVACY-002), "What NetMeter checks",
 * then "Special access" and "Permissions" with one row per capability ("{n} apps", or "Not available on this
 * device" with why). A readable row opens its list of apps. No business logic.
 */
@Composable
internal fun PrivacyScreen(
    uiState: PrivacyUiState,
    onNavigateUp: () -> Unit,
    onCheckAgain: () -> Unit,
    onToggleLimits: () -> Unit,
    onOpenCapability: (key: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_privacy_title),
                onNavigateUp = onNavigateUp,
                actions = { CheckAgainButton(onCheckAgain) },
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
                    .testTag(PrivacyTestTags.LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val content = uiState.content
                item(key = "header") { Header((content as? ScanContent.Result)?.value?.privacyDashboardHint == true) }
                item(key = "limits") {
                    VisibleLimitsCard(
                        expanded = uiState.limitsExpanded,
                        onToggle = onToggleLimits,
                        modifier = Modifier.testTag(PrivacyTestTags.LIMITS),
                    )
                }
                // One status item in every state, so TalkBack announces the check's changes (V0.95 step 5).
                item(key = "status") { ScanStatus(content, onCheckAgain) }
                if (content is ScanContent.Result) {
                    statusLines(content.value)
                    groups(content.value, onOpenCapability)
                }
            }
        }
    }
}

@Composable
private fun Header(privacyDashboardHint: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = stringResource(R.string.feature_privacy_header), style = MaterialTheme.typography.bodyLarge)
        if (privacyDashboardHint) {
            Text(
                text = stringResource(R.string.feature_privacy_header_dashboard),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun LazyListScope.groups(overview: PrivacyOverview, onOpenCapability: (String) -> Unit) {
    group("special", R.string.feature_privacy_group_special_access, overview.specialAccess, onOpenCapability)
    group("permissions", R.string.feature_privacy_group_permissions, overview.permissions, onOpenCapability)
}

private fun LazyListScope.group(
    key: String,
    title: Int,
    rows: List<CapabilityRow>,
    onOpenCapability: (String) -> Unit,
) {
    item(key = "heading:$key") { SectionHeading(stringResource(title)) }
    items(rows, key = { it.capability.key }) { row -> CapabilityRowItem(row) { onOpenCapability(row.capability.key) } }
}

/**
 * One capability: its name and "{n} apps"; one button for TalkBack ("Camera, 3 apps"). A capability Android does
 * not let NetMeter read is not a button and says why.
 */
@Composable
private fun CapabilityRowItem(row: CapabilityRow, onOpen: () -> Unit) {
    // V0.95 step 5 (WCAG 1.3.1): a row Android doesn't let NetMeter read is no button, but TalkBack still reads it as
    // one item ("Camera, Not available on this device, …").
    val clickable = if (row.readable) {
        Modifier.clickable(role = Role.Button, onClick = onOpen)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .testTag(PrivacyTestTags.row(row.capability.key))
            .then(clickable)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = stringResource(row.capability.nameRes()), style = MaterialTheme.typography.titleMedium)
            if (row.readable) {
                Text(
                    text = pluralStringResource(R.plurals.feature_privacy_app_count, row.count, row.count),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    text = stringResource(R.string.feature_privacy_not_available),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.feature_privacy_not_available_why),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (row.readable) Icon(painter = painterResource(NetMeterIcons.ChevronRight), contentDescription = null)
    }
}

/**
 * Why NetMeter didn't compare capabilities with data use (V0.7 step 10), and how many apps are still learning their
 * baseline (V0.9 step 8, RISK-068), above the groups; each only when there is something to say.
 */
private fun LazyListScope.statusLines(overview: PrivacyOverview) {
    overview.correlationStatus?.let { status ->
        item(key = "correlation") {
            Text(
                text = status.resolve(appName = ""),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(PrivacyTestTags.CORRELATION_STATUS),
            )
        }
    }
    overview.learningStatus?.let { status ->
        item(key = "learning") {
            Text(
                text = status.resolve(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(PrivacyTestTags.LEARNING_STATUS),
            )
        }
    }
}
