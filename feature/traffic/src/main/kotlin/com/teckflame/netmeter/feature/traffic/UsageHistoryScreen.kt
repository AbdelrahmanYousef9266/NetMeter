package com.teckflame.netmeter.feature.traffic

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val MinTouchTarget = 48.dp
private val ExportProgressSize = 16.dp

/** Export events of UI-SCR-022 (OD-035); the route connects them to [HistoryExportViewModel] and the file picker. */
internal data class HistoryExportActions(
    val onExport: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/**
 * Stateless Usage history screen (UI-SCR-022, UI/UX spec §3c). Renders [uiState] and [export] and reports user
 * events. [loadIcon] and [loadLabel] look up an installed app off the main thread; tests pass lambdas. No business
 * logic. "Export" is disabled while there is no stored history and while a file is being written.
 */
@Composable
internal fun UsageHistoryScreen(
    uiState: UsageHistoryUiState,
    onNavigateUp: () -> Unit,
    onPeriodSelected: (HistoryPeriod) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    loadIcon: suspend (packageName: String, sizePx: Int) -> ImageBitmap?,
    loadLabel: suspend (packageName: String) -> String?,
    modifier: Modifier = Modifier,
    export: HistoryExportUiState = HistoryExportUiState(),
    exportActions: HistoryExportActions = HistoryExportActions(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    ExportMessageSnackbar(export.message, snackbarHostState, exportActions.onMessageShown)
    if (export.confirming) ExportWarningDialog(exportActions.onDismiss, exportActions.onConfirm)
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_traffic_history_title),
                onNavigateUp = onNavigateUp,
                actions = {
                    ExportAction(
                        enabled = uiState.content != UsageHistoryContent.NoHistoryYet,
                        inProgress = export.inProgress,
                        onExport = exportActions.onExport,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    .testTag(TrafficTestTags.HISTORY_LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                (uiState.copyStatus as? HistoryCopyStatus.Stopped)?.let { stopped ->
                    item(key = "stopped") { CopyStopped(stopped, onSetUpUsageAccess) }
                }
                item(key = "period") { PeriodSelector(uiState.period, onPeriodSelected) }
                content(uiState.period, uiState.content, onPrevious, onNext, onRetry, loadIcon, loadLabel)
            }
        }
    }
}

/**
 * The top bar's "Export" (OD-035). While the file is written (about 2 s for a year of history on the reference
 * phone), it is disabled and shows a small progress indicator described as "Exporting usage history", so an export
 * cannot be started twice.
 */
@Composable
private fun ExportAction(enabled: Boolean, inProgress: Boolean, onExport: () -> Unit) {
    TextButton(
        onClick = onExport,
        enabled = enabled && !inProgress,
        modifier = Modifier.heightIn(min = MinTouchTarget).widthIn(min = MinTouchTarget),
    ) {
        if (inProgress) {
            val description = stringResource(R.string.feature_traffic_history_exporting)
            CircularProgressIndicator(
                modifier = Modifier
                    .size(ExportProgressSize)
                    .semantics { contentDescription = description },
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(stringResource(R.string.feature_traffic_history_export))
    }
}

/** OD-035: the warning before Android's file picker opens. "Cancel" first; both buttons the same style and size. */
@Composable
private fun ExportWarningDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // V0.95 step 5: the title is a heading for TalkBack.
        title = {
            Text(
                text = stringResource(R.string.feature_traffic_history_export_title),
                modifier = Modifier.semantics { heading() },
            )
        },
        // V0.95 step 5 (NFR-A11Y-002): the message scrolls when it doesn't fit (200 % font, largest display size).
        text = {
            Text(
                text = stringResource(R.string.feature_traffic_history_export_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(stringResource(R.string.feature_traffic_history_export_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(stringResource(R.string.feature_traffic_history_export_confirm))
            }
        },
    )
}

/** Shows an export result once; it is marked shown first, so a rotation does not show it again. */
@Composable
private fun ExportMessageSnackbar(message: ExportMessage?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val text = message?.let {
        stringResource(
            when (it) {
                ExportMessage.EXPORTED -> R.string.feature_traffic_history_exported
                ExportMessage.FAILED -> R.string.feature_traffic_history_export_failed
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

private fun LazyListScope.content(
    period: HistoryPeriod,
    content: UsageHistoryContent,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    loadIcon: suspend (String, Int) -> ImageBitmap?,
    loadLabel: suspend (String) -> String?,
) {
    when (content) {
        UsageHistoryContent.Loading -> item(key = "loading") {
            val description = stringResource(R.string.feature_traffic_loading)
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
            }
        }

        UsageHistoryContent.Error -> item(key = "error") {
            ErrorWithRetry(message = stringResource(R.string.feature_traffic_history_error), onRetry = onRetry)
        }

        UsageHistoryContent.NoHistoryYet -> item(key = "none") {
            Text(
                text = stringResource(R.string.feature_traffic_history_none_yet),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        is UsageHistoryContent.Report -> {
            item(key = "navigation") { PeriodNavigation(period, content, onPrevious, onNext) }
            if (content.hasData) {
                item(key = "device") { WholeDevice(content.device) }
                items(items = content.rows, key = { it.key }) { row -> UsageRowItem(row, loadIcon, loadLabel) }
            } else {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.feature_traffic_history_period_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            item(key = "footer") {
                Text(
                    text = stringResource(R.string.feature_traffic_history_footer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "History stopped on {date} because Usage Access is off." and "Set up"; without a date, the V0.3 text. */
@Composable
private fun CopyStopped(stopped: HistoryCopyStatus.Stopped, onSetUp: () -> Unit) {
    val since = stopped.since
    if (since == null) {
        NeedsUsageAccess(onSetUp)
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val date = since.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.feature_traffic_history_stopped, date),
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = onSetUp, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text(text = stringResource(R.string.feature_traffic_set_up))
        }
    }
}

/** "Day", "Week", "Month": equal width, each at least 48 dp tall. */
@Composable
private fun PeriodSelector(selected: HistoryPeriod, onPeriodSelected: (HistoryPeriod) -> Unit) {
    val periods = listOf(
        HistoryPeriod.DAY to stringResource(R.string.feature_traffic_history_period_day),
        HistoryPeriod.WEEK to stringResource(R.string.feature_traffic_history_period_week),
        HistoryPeriod.MONTH to stringResource(R.string.feature_traffic_history_period_month),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        periods.forEachIndexed { index, (period, label) ->
            SegmentedButton(
                selected = period == selected,
                onClick = { onPeriodSelected(period) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = periods.size),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchTarget),
            ) {
                Text(text = label)
            }
        }
    }
}

/** Previous / the period / Next. The buttons are disabled where no stored day can be. */
@Composable
private fun PeriodNavigation(
    period: HistoryPeriod,
    report: UsageHistoryContent.Report,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = report.canGoBack) {
            Icon(
                painter = painterResource(NetMeterIcons.ChevronLeft),
                contentDescription = stringResource(R.string.feature_traffic_history_previous),
            )
        }
        Text(
            text = periodLabel(period, report.from, report.toExclusive),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        IconButton(onClick = onNext, enabled = report.canGoForward) {
            Icon(
                painter = painterResource(NetMeterIcons.ChevronRight),
                contentDescription = stringResource(R.string.feature_traffic_history_next),
            )
        }
    }
}

/**
 * The period in the user's locale: a day ("Mon, Oct 5"), a week ("Oct 5 – Oct 11"), or a month ("October 2026").
 * The year is added to days and weeks outside the current year.
 */
@Composable
private fun periodLabel(period: HistoryPeriod, from: LocalDate, toExclusive: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val withYear = from.year != LocalDate.now().year || toExclusive.minusDays(1).year != from.year
    fun format(day: LocalDate, skeleton: String) = day.format(
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale),
    )
    return when (period) {
        HistoryPeriod.DAY -> format(from, if (withYear) "EEEMMMdyyyy" else "EEEMMMd")

        HistoryPeriod.WEEK -> stringResource(
            R.string.feature_traffic_history_week_range,
            format(from, if (withYear) "MMMdyyyy" else "MMMd"),
            format(toExclusive.minusDays(1), if (withYear) "MMMdyyyy" else "MMMd"),
        )

        HistoryPeriod.MONTH -> format(from, "MMMMyyyy")
    }
}

@Preview
@Composable
private fun UsageHistoryScreenPreview() {
    NetMeterTheme(dynamicColor = false) {
        UsageHistoryScreen(
            uiState = UsageHistoryUiState(
                period = HistoryPeriod.WEEK,
                content = UsageHistoryContent.Report(
                    from = LocalDate.of(2026, 10, 5),
                    toExclusive = LocalDate.of(2026, 10, 12),
                    device = DeviceUsage(ByteCounts(9_000_000_000, 400_000_000), ByteCounts(700_000_000, 20_000_000)),
                    rows = listOf(
                        AppUsageRowUi(
                            "pkg:com.example.browser",
                            RowTitle.Package("com.example.browser"),
                            "com.example.browser",
                            2_100_000_000,
                            2_000_000_000,
                            100_000_000,
                            1_900_000_000,
                            200_000_000,
                        ),
                    ),
                    hasData = true,
                    canGoBack = true,
                    canGoForward = false,
                ),
                copyStatus = HistoryCopyStatus.Copying,
            ),
            onNavigateUp = {},
            onPeriodSelected = {},
            onPrevious = {},
            onNext = {},
            onRetry = {},
            onSetUpUsageAccess = {},
            loadIcon = { _, _ -> null },
            loadLabel = { "Browser" },
        )
    }
}
