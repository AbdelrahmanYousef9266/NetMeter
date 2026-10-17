package com.teckflame.netmeter.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod

/** Test tag of the scrollable Data management content. */
const val DATA_MANAGEMENT_LIST_TAG = "data_management_list"

private val MinTouchTarget = 48.dp

/** User events of Data management; the route connects them to [DataManagementViewModel]. */
internal data class DataManagementActions(
    val onNavigateUp: () -> Unit = {},
    val onRetentionSelected: (RetentionPeriod) -> Unit = {},
    val onRetentionConfirmed: () -> Unit = {},
    val onRetentionDismissed: () -> Unit = {},
    val onDeleteAll: () -> Unit = {},
    val onDeleteAllConfirmed: () -> Unit = {},
    val onDeleteAllDismissed: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/**
 * Stateless Data management screen (UI-SCR-023, UI/UX spec §3c): the history period and delete all, each with its
 * confirmation. No warning colours; only the confirming button of a deleting dialog uses the error colour.
 */
@Composable
internal fun DataManagementScreen(
    uiState: DataManagementUiState,
    actions: DataManagementActions,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    DataMessageSnackbar(uiState.message, snackbarHostState, actions.onMessageShown)
    uiState.pendingRetention?.let { pending ->
        val period = stringResource(pending.label())
        ConfirmDialog(
            title = stringResource(R.string.feature_settings_retention_confirm_title, period),
            body = stringResource(R.string.feature_settings_retention_confirm_body, period),
            confirm = stringResource(R.string.feature_settings_retention_confirm),
            onConfirm = actions.onRetentionConfirmed,
            onDismiss = actions.onRetentionDismissed,
        )
    }
    if (uiState.confirmingDeleteAll) {
        ConfirmDialog(
            title = stringResource(R.string.feature_settings_delete_all_confirm_title),
            body = stringResource(R.string.feature_settings_delete_all_confirm_body),
            confirm = stringResource(R.string.feature_settings_delete_all_confirm),
            onConfirm = actions.onDeleteAllConfirmed,
            onDismiss = actions.onDeleteAllDismissed,
        )
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_settings_data_management_title),
                onNavigateUp = actions.onNavigateUp,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .testTag(DATA_MANAGEMENT_LIST_TAG)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RetentionSection(uiState, actions.onRetentionSelected)
            DeleteAllSection(enabled = !uiState.working, onDeleteAll = actions.onDeleteAll)
        }
    }
}

@Composable
private fun RetentionSection(uiState: DataManagementUiState, onSelected: (RetentionPeriod) -> Unit) {
    SectionHeading(stringResource(R.string.feature_settings_retention_heading))
    Column(modifier = Modifier.selectableGroup()) {
        RetentionPeriod.entries.forEach { period ->
            RetentionRow(
                period = period,
                selected = period == uiState.retention,
                enabled = uiState.retention != null && !uiState.working,
                onSelected = onSelected,
            )
        }
    }
    BodyText(stringResource(R.string.feature_settings_retention_supporting))
}

@Composable
private fun RetentionRow(
    period: RetentionPeriod,
    selected: Boolean,
    enabled: Boolean,
    onSelected: (RetentionPeriod) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { onSelected(period) }
            .padding(horizontal = 16.dp),
    ) {
        Row(modifier = Modifier.heightIn(min = MinTouchTarget), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
            Text(
                text = stringResource(period.label()),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
        if (period == RetentionPeriod.DAYS_365) {
            Text(
                text = stringResource(R.string.feature_settings_retention_year_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 40.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun DeleteAllSection(enabled: Boolean, onDeleteAll: () -> Unit) {
    SectionHeading(stringResource(R.string.feature_settings_delete_all_heading))
    BodyText(stringResource(R.string.feature_settings_delete_all_text))
    OutlinedButton(
        onClick = onDeleteAll,
        enabled = enabled,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .heightIn(min = MinTouchTarget),
    ) { Text(stringResource(R.string.feature_settings_delete_all_button)) }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .semantics { heading() },
    )
}

@Composable
private fun BodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** "Cancel" first; both buttons the same style and size; the confirming one in the error colour (Material 3). */
@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // V0.95 step 5: the title is a heading for TalkBack.
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        // V0.95 step 5 (NFR-A11Y-002): the message scrolls when it doesn't fit (200 % font, largest display size).
        text = { Text(body, modifier = Modifier.verticalScroll(rememberScrollState())) },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(stringResource(R.string.feature_settings_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(confirm, color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

/** Shows a result once; it is marked shown first, so a rotation does not show it again. */
@Composable
private fun DataMessageSnackbar(message: DataMessage?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val text = message?.let {
        stringResource(
            when (it) {
                DataMessage.DELETED -> R.string.feature_settings_delete_all_done
                DataMessage.DELETE_FAILED -> R.string.feature_settings_delete_all_failed
                DataMessage.RETENTION_FAILED -> R.string.feature_settings_retention_failed
            },
        )
    }
    LaunchedEffect(text) {
        if (text != null) {
            onShown()
            hostState.showSnackbar(text)
        }
    }
}

private fun RetentionPeriod.label(): Int = when (this) {
    RetentionPeriod.DAYS_30 -> R.string.feature_settings_retention_30_days
    RetentionPeriod.DAYS_90 -> R.string.feature_settings_retention_90_days
    RetentionPeriod.DAYS_365 -> R.string.feature_settings_retention_1_year
}

@Preview
@Composable
private fun DataManagementScreenPreview() {
    NetMeterTheme(dynamicColor = false) {
        DataManagementScreen(
            uiState = DataManagementUiState(retention = RetentionPeriod.DAYS_90),
            actions = DataManagementActions(),
        )
    }
}
