package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.DestructiveOutlinedButton
import com.teckflame.netmeter.core.designsystem.component.HeaderAction
import com.teckflame.netmeter.core.designsystem.component.HeaderCard
import com.teckflame.netmeter.core.designsystem.component.HeaderDetails
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.findingui.app.ResetBaselineDialog
import com.teckflame.netmeter.core.findingui.app.installSourceText
import com.teckflame.netmeter.core.findingui.app.learningText
import com.teckflame.netmeter.core.findingui.app.nameRes
import com.teckflame.netmeter.core.findingui.app.onText
import com.teckflame.netmeter.core.findingui.app.resolve
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.teckflame.netmeter.core.designsystem.R as DesignR
import com.teckflame.netmeter.core.findingui.R as FindingR

/** Hex characters of the signing-certificate digest shown before "…" (UI/UX spec §3d). */
private const val SHORT_DIGEST_LENGTH = 16

/**
 * Stateless app detail (UI-SCR-030 app detail): name and package, version, install source by category (OD-053),
 * install and update days, signing certificate, the app's findings, "Access this app has", and "Open app info"
 * (FR-APPSEC-005).
 */
@Suppress("LongParameterList") // One callback per user event; named at the call site.
@Composable
internal fun AppDetailScreen(
    uiState: AppDetailUiState,
    packageName: String,
    onNavigateUp: () -> Unit,
    onCheckAgain: () -> Unit,
    onToggleSigner: () -> Unit,
    onOpenFinding: (packageName: String, findingId: String) -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
    display: DisplayLookups = DisplayLookups.None,
    baselineReset: BaselineResetActions = BaselineResetActions(),
) {
    val name = appName(packageName, display)
    Scaffold(
        modifier = modifier,
        topBar = {
            // V0.96 UX-12 (L-17): a short title; the full name is in the header card.
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_appsecurity_app_details_title),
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
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag(AppSecurityTestTags.APP_DETAIL),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScanStatus(uiState.content, onCheckAgain)
                when (val content = uiState.content) {
                    ScanContent.Loading, ScanContent.Error -> Unit

                    is ScanContent.Result -> {
                        val detail = content.value
                        if (detail == null) {
                            Text(
                                text = stringResource(R.string.feature_appsecurity_app_not_found),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        } else {
                            Detail(detail, name, uiState.signerExpanded, onToggleSigner, display, onOpenAppInfo)
                            Findings(detail, name) { onOpenFinding(packageName, it) }
                            AccessLines(detail.access)
                            if (detail.hasBaseline) ResetBaselineButton(baselineReset.onRequested)
                        }
                    }
                }
            }
        }
    }
    if (uiState.confirmingBaselineReset) {
        ResetBaselineDialog(name, baselineReset.onCancelled, baselineReset.onConfirmed)
    }
}

/**
 * "Reset what NetLucid learned" for an app with a baseline (V0.9 step 8, FR-BASELINE-004), at the end; V0.96 D-9: in
 * the error colour, as it deletes what was learned ("Open app info" is in the header card).
 */
@Composable
private fun ResetBaselineButton(onResetBaseline: () -> Unit) {
    DestructiveOutlinedButton(
        stringResource(FindingR.string.feature_appsecurity_reset_baseline),
        onClick = onResetBaseline,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Detail(
    detail: AppDetail,
    name: String,
    signerExpanded: Boolean,
    onToggleSigner: () -> Unit,
    display: DisplayLookups,
    onOpenAppInfo: () -> Unit,
) {
    val app = detail.app.app
    val version by produceState<String?>(initialValue = null, app.packageName) {
        value = display.version(app.packageName)
    }
    val installer = detail.app.installSource.installerPackage
    val installerName = installer?.let { appName(it, display) }
    // V0.96 UX-10, UX-12: the header card: the app's icon, its full name, the package name and the version (each its
    // own line, as before step 4: the package name tells a look-alike from the real app), and "Open app info" as the
    // screen's one filled button (UX-13).
    HeaderCard(
        title = name,
        details = HeaderDetails(
            subtitle = listOfNotNull(
                app.packageName,
                version?.let { stringResource(R.string.feature_appsecurity_version, it) },
            ),
            action = HeaderAction(stringResource(FindingR.string.feature_appsecurity_action_app_info), onOpenAppInfo),
        ),
        icon = { AppIcon(app.packageName, display) },
    )
    Text(text = detail.app.installSourceText().resolve(name, installerName), style = MaterialTheme.typography.bodyLarge)
    InstallDays(app)
    app.signerDigests.forEach { digest -> SignerLine(digest, signerExpanded, onToggleSigner) }
}

@Composable
private fun InstallDays(app: InstalledApp) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    fun day(instant: Instant): String = instant.atZone(ZoneId.systemDefault()).toLocalDate().format(formatter)
    app.firstInstalled?.let { Text(stringResource(R.string.feature_appsecurity_installed_on, day(it))) }
    app.lastUpdated?.let { Text(stringResource(R.string.feature_appsecurity_updated_on, day(it))) }
}

/** The first 16 hex characters and "…"; the full value, selectable, after a tap (UI/UX spec §3d). */
@Composable
private fun SignerLine(digest: String, expanded: Boolean, onToggle: () -> Unit) {
    val action = stringResource(
        if (expanded) R.string.feature_appsecurity_signer_show_short else R.string.feature_appsecurity_signer_show_full,
    )
    // V0.95 step 5 (WCAG 4.1.2): the line expands and collapses, so TalkBack reads its state too.
    val state = stringResource(
        if (expanded) DesignR.string.core_designsystem_expanded else DesignR.string.core_designsystem_collapsed,
    )
    val text = if (expanded) {
        stringResource(R.string.feature_appsecurity_signer_full, digest)
    } else {
        stringResource(R.string.feature_appsecurity_signer_short, digest.take(SHORT_DIGEST_LENGTH))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClickLabel = action, role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (expanded) {
            SelectionContainer { Text(text = text, style = MaterialTheme.typography.bodyMedium) }
        } else {
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Findings(detail: AppDetail, name: String, onOpenFinding: (findingId: String) -> Unit) {
    SectionHeading(stringResource(R.string.feature_appsecurity_findings_heading))
    // V0.9 step 8 (RISK-068): an app still learning shows the learning line, never "No findings". Step 9 (owner): with
    // no other finding, a second line says the other checks found nothing.
    if (detail.learning) {
        Text(
            text = learningText().resolve(name),
            modifier = Modifier.testTag(AppSecurityTestTags.LEARNING),
        )
        if (detail.findings.isEmpty()) {
            Text(
                text = stringResource(FindingR.string.core_findingui_status_learning_no_other_findings),
                modifier = Modifier.testTag(AppSecurityTestTags.LEARNING_NO_OTHER_FINDINGS),
            )
        }
    } else if (detail.findings.isEmpty()) {
        Text(text = stringResource(R.string.feature_appsecurity_no_findings_at_all))
    }
    detail.findings.forEach { finding ->
        AppFindingRow(finding, AppRowUi(detail.app, finding), name) { onOpenFinding(finding.id) }
    }
}

/** "Access this app has": "turned on" for settings, "allowed" for app-ops and permissions; never "running". */
@Composable
private fun AccessLines(lines: List<AccessLine>) {
    SectionHeading(stringResource(R.string.feature_appsecurity_access_heading))
    if (lines.isEmpty()) Text(text = stringResource(R.string.feature_appsecurity_access_none))
    val allowed = stringResource(FindingR.string.feature_appsecurity_allowed)
    val notAvailable = stringResource(R.string.feature_appsecurity_not_available)
    lines.forEach { line ->
        val text = when (line) {
            is AccessLine.On -> line.access.onText().resolve(appName = "")

            is AccessLine.NotAvailable -> stringResource(
                FindingR.string.feature_appsecurity_access_line,
                stringResource(line.access.nameRes()),
                notAvailable,
            )

            is AccessLine.Permission ->
                stringResource(
                    FindingR.string.feature_appsecurity_access_line,
                    stringResource(line.group.nameRes()),
                    allowed,
                )
        }
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}
