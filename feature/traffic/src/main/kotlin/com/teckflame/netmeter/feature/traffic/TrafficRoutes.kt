package com.teckflame.netmeter.feature.traffic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.temporal.WeekFields

/*
 * Routes connect each ViewModel to its stateless screen. Collection is lifecycle-aware, so it stops when a screen is
 * below STARTED and the ViewModels release the sampler (NFR-BATTERY-001). Each time a screen is resumed (first
 * display, back from Android's settings, back from the background) it tells its ViewModel, which checks Usage
 * Access again.
 */

@Composable
internal fun TrafficRoute(
    onNavigateUp: () -> Unit,
    onOpenAppUsage: () -> Unit,
    onOpenUsageHistory: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrafficViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose {}
    }
    TrafficScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onRetry = viewModel::onRetry,
        onOpenAppUsage = onOpenAppUsage,
        onOpenUsageHistory = onOpenUsageHistory,
        onSetUpUsageAccess = onSetUpUsageAccess,
        modifier = modifier,
    )
}

@Composable
internal fun AppUsageRoute(
    onNavigateUp: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppUsageViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose {}
    }
    AppUsageScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onRefresh = viewModel::onRefresh,
        onRangeSelected = viewModel::onRangeSelected,
        onSetUpUsageAccess = onSetUpUsageAccess,
        loadIcon = viewModel::icon,
        modifier = modifier,
    )
}

@Composable
internal fun UsageHistoryRoute(
    onNavigateUp: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UsageHistoryViewModel = hiltViewModel(),
    exportViewModel: HistoryExportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val export by exportViewModel.uiState.collectAsStateWithLifecycle()
    // OD-035: Android's file picker (ACTION_CREATE_DOCUMENT); needs no permission and adds nothing to the manifest.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(CSV_MIME_TYPE)) { uri ->
        exportViewModel.onTargetChosen(uri?.toString())
    }
    val locale = LocalConfiguration.current.locales[0]
    LaunchedEffect(viewModel, locale) {
        viewModel.onFirstDayOfWeek(WeekFields.of(locale).firstDayOfWeek)
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose {}
    }
    UsageHistoryScreen(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onPeriodSelected = viewModel::onPeriodSelected,
        onPrevious = viewModel::onPrevious,
        onNext = viewModel::onNext,
        onRetry = viewModel::onRetry,
        onSetUpUsageAccess = onSetUpUsageAccess,
        loadIcon = viewModel::icon,
        loadLabel = viewModel::label,
        modifier = modifier,
        export = export,
        exportActions = HistoryExportActions(
            onExport = exportViewModel::onExport,
            onDismiss = exportViewModel::onDismiss,
            onConfirm = { picker.launch(exportViewModel.onConfirm()) },
            onMessageShown = exportViewModel::onMessageShown,
        ),
    )
}

private const val CSV_MIME_TYPE = "text/csv"

@Composable
internal fun UsageAccessRationaleRoute(
    onNavigateUp: () -> Unit,
    onNotNow: () -> Unit,
    onGranted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UsageAccessRationaleViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.onVisible()
        onPauseOrDispose {}
    }
    LaunchedEffect(uiState.granted) {
        if (uiState.granted) onGranted()
    }
    UsageAccessRationaleScreen(
        showRestrictedHelp = uiState.showRestrictedHelp,
        onNavigateUp = onNavigateUp,
        onContinue = {
            viewModel.onContinue()
            context.startFirst(usageAccessSettingsIntents(context.packageName))
        },
        onNotNow = onNotNow,
        onOpenAppInfo = { context.startFirst(listOf(appInfoIntent(context.packageName))) },
        modifier = modifier,
    )
}
