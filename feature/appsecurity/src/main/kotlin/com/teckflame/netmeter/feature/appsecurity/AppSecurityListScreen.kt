package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.DestructiveTextButton
import com.teckflame.netmeter.core.designsystem.component.ExpandableHeading
import com.teckflame.netmeter.core.designsystem.component.InlineTextButton
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.TopBarAction
import com.teckflame.netmeter.core.designsystem.component.VisibleLimitsCard
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.findingui.PartialScanNote
import com.teckflame.netmeter.core.findingui.app.UiPlural
import com.teckflame.netmeter.core.findingui.app.resolve

/**
 * Stateless App Security list (UI-SCR-030, UI/UX spec §3d): the "What NetMeter checks" card first, then "Review
 * recommended" and "For your information", then the collapsed "No findings", "Reviewed", and "Dismissed" sections
 * with "Reset reviewed findings". Renders [uiState] and reports events; no business logic.
 */
@Composable
internal fun AppSecurityListScreen(
    uiState: AppSecurityListUiState,
    actions: AppSecurityListActions,
    modifier: Modifier = Modifier,
    display: DisplayLookups = DisplayLookups.None,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_appsecurity_title),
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
                    .testTag(AppSecurityTestTags.LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "limits") {
                    VisibleLimitsCard(
                        expanded = uiState.limitsExpanded,
                        onToggle = actions.onToggleLimits,
                        modifier = Modifier.testTag(AppSecurityTestTags.LIMITS),
                    )
                }
                listContent(uiState, actions, display)
            }
        }
    }
    if (uiState.confirmingReset) ResetDialog(actions.onResetCancelled, actions.onResetConfirmed)
}

/** "Check again" (refresh icon, at least 48 × 48 dp). */
@Composable
internal fun CheckAgainButton(onCheckAgain: () -> Unit) {
    // V0.96 UX-14: the one top-bar pattern (icon, label for TalkBack and as a tooltip, 48 dp).
    TopBarAction(
        icon = NetMeterIcons.Refresh,
        label = stringResource(R.string.feature_appsecurity_check_again),
        onClick = onCheckAgain,
    )
}

private fun LazyListScope.listContent(
    uiState: AppSecurityListUiState,
    actions: AppSecurityListActions,
    display: DisplayLookups,
) {
    // One status item in every state, so TalkBack announces the check's changes (V0.95 step 5).
    item(key = "status") { ScanStatus(uiState.content, actions.onCheckAgain) }
    (uiState.content as? ScanContent.Result)?.let { sections(it.value, uiState.expanded, actions, display) }
}

private fun LazyListScope.sections(
    sections: AppSecuritySections,
    expanded: Set<CollapsibleSection>,
    actions: AppSecurityListActions,
    display: DisplayLookups,
) {
    if (sections.incompleteApps > 0) item(key = "partialScan") { PartialScanNote() }
    if (sections.noFindingsAtAll) {
        item(key = "noFindingsAtAll") {
            Text(
                text = stringResource(R.string.feature_appsecurity_no_findings_at_all),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
    appSection("review", sections.reviewRecommended, R.string.feature_appsecurity_section_review, actions, display)
    appSection("info", sections.forYourInformation, R.string.feature_appsecurity_section_info, actions, display)

    // V0.9 step 8 (RISK-068): apps still learning their baseline, never under "No findings".
    if (sections.learning.isNotEmpty()) {
        val title = R.string.feature_appsecurity_section_learning
        collapsible(CollapsibleSection.LEARNING, expanded, actions, { stringResource(title, sections.learning.size) }) {
            items(sections.learning, key = { "learning:${it.packageName}" }) { row ->
                AppRow(row, display) { actions.onOpenApp(row.packageName) }
            }
        }
    }
    val noFindings = UiPlural(R.plurals.feature_appsecurity_section_no_findings, sections.noFindings.size)
    collapsible(CollapsibleSection.NO_FINDINGS, expanded, actions, { noFindings.resolve() }) {
        items(sections.noFindings, key = { "none:${it.packageName}" }) { row ->
            AppRow(row, display) { actions.onOpenApp(row.packageName) }
        }
    }
    findingSection(CollapsibleSection.REVIEWED, sections.reviewed, expanded, actions, display)
    findingSection(CollapsibleSection.DISMISSED, sections.dismissed, expanded, actions, display)
    if (sections.hasMarks) {
        item(key = "reset") {
            InlineTextButton(stringResource(R.string.feature_appsecurity_reset), onClick = actions.onResetRequested)
        }
    }
}

private fun LazyListScope.appSection(
    key: String,
    rows: List<AppRowUi>,
    title: Int,
    actions: AppSecurityListActions,
    display: DisplayLookups,
) {
    if (rows.isEmpty()) return
    item(key = "heading:$key") { SectionHeading(stringResource(title, rows.size)) }
    items(rows, key = { "$key:${it.packageName}" }) { row ->
        AppRow(row, display) { actions.onOpenApp(row.packageName) }
    }
}

private fun LazyListScope.findingSection(
    section: CollapsibleSection,
    rows: List<FindingRowUi>,
    expanded: Set<CollapsibleSection>,
    actions: AppSecurityListActions,
    display: DisplayLookups,
) {
    if (rows.isEmpty()) return
    val title = if (section == CollapsibleSection.REVIEWED) {
        R.string.feature_appsecurity_section_reviewed
    } else {
        R.string.feature_appsecurity_section_dismissed
    }
    collapsible(section, expanded, actions, { stringResource(title, rows.size) }) {
        items(rows, key = { "${section.name}:${it.finding.id}" }) { row ->
            FindingRow(row, display) { actions.onOpenFinding(row.app.app.packageName, row.finding.id) }
        }
    }
}

private fun LazyListScope.collapsible(
    section: CollapsibleSection,
    expanded: Set<CollapsibleSection>,
    actions: AppSecurityListActions,
    title: @Composable () -> String,
    content: LazyListScope.() -> Unit,
) {
    val open = section in expanded
    item(key = "section:${section.name}") {
        ExpandableHeading(text = title(), expanded = open, onToggle = { actions.onToggleSection(section) })
    }
    if (open) content()
}

/**
 * "Reset reviewed findings?" with "Cancel" and "Reset", equal size, at least 48 dp high (UI/UX spec §3d); the title is
 * a heading for TalkBack.
 */
@Composable
private fun ResetDialog(onCancel: () -> Unit, onReset: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(
                text = stringResource(R.string.feature_appsecurity_reset_title),
                modifier = Modifier.semantics { heading() },
            )
        },
        // V0.95 step 5 (NFR-A11Y-002): the message scrolls when it doesn't fit (200 % font, largest display size).
        text = {
            Text(
                text = stringResource(R.string.feature_appsecurity_reset_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        // V0.95 step 5: 48 dp buttons (the design system's buttons); V0.96 D-9: "Reset" removes the marks, so it is in
        // the error colour.
        dismissButton = { InlineTextButton(stringResource(R.string.feature_appsecurity_cancel), onClick = onCancel) },
        confirmButton = {
            DestructiveTextButton(stringResource(R.string.feature_appsecurity_reset_confirm), onClick = onReset)
        },
    )
}
