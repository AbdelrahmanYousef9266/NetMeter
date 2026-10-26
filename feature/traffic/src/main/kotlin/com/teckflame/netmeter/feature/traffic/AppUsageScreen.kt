package com.teckflame.netmeter.feature.traffic

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.TopBarAction
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange

private val IconSize = 40.dp
private val MinTouchTarget = 48.dp

/**
 * Stateless App usage screen (UI-SCR-021). Renders [uiState] and reports user events. [loadIcon] loads an app icon
 * off the main thread; tests pass a lambda that returns null. No business logic.
 */
@Composable
internal fun AppUsageScreen(
    uiState: AppUsageUiState,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onRangeSelected: (UsageRange) -> Unit,
    onSetUpUsageAccess: () -> Unit,
    loadIcon: suspend (packageName: String, sizePx: Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_traffic_app_usage_title),
                onNavigateUp = onNavigateUp,
                actions = {
                    // V0.96 UX-14: the one top-bar pattern (icon, label for TalkBack and as a tooltip, 48 dp).
                    TopBarAction(
                        icon = NetMeterIcons.Refresh,
                        label = stringResource(R.string.feature_traffic_refresh),
                        onClick = onRefresh,
                    )
                },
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
                    .testTag(TrafficTestTags.APP_USAGE_LIST),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "range") { RangeSelector(uiState.range, onRangeSelected) }
                content(uiState.content, onRefresh, onSetUpUsageAccess, loadIcon)
            }
        }
    }
}

private fun LazyListScope.content(
    content: AppUsageContent,
    onRetry: () -> Unit,
    onSetUpUsageAccess: () -> Unit,
    loadIcon: suspend (String, Int) -> ImageBitmap?,
) {
    when (content) {
        AppUsageContent.Loading -> item(key = "loading") {
            val description = stringResource(R.string.feature_traffic_loading)
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
            }
        }

        AppUsageContent.NotGranted -> item(key = "notGranted") { NeedsUsageAccess(onSetUpUsageAccess) }

        AppUsageContent.Error -> item(key = "error") {
            ErrorWithRetry(message = stringResource(R.string.feature_traffic_app_usage_error), onRetry = onRetry)
        }

        is AppUsageContent.Content -> {
            content.device?.let { device -> item(key = "device") { WholeDevice(device) } }
            if (content.rows.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.feature_traffic_app_usage_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                items(items = content.rows, key = { it.key }) { row -> UsageRowItem(row, loadIcon) }
            }
            item(key = "footer") {
                Text(
                    text = stringResource(R.string.feature_traffic_app_usage_footer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Today" and "Last 24 hours", equal width, each at least 48 dp tall. */
@Composable
private fun RangeSelector(selected: UsageRange, onRangeSelected: (UsageRange) -> Unit) {
    val ranges = listOf(
        UsageRange.TODAY to stringResource(R.string.feature_traffic_range_today),
        UsageRange.LAST_24_HOURS to stringResource(R.string.feature_traffic_range_last_24_hours),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        ranges.forEachIndexed { index, (range, label) ->
            SegmentedButton(
                selected = range == selected,
                onClick = { onRangeSelected(range) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = ranges.size),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTouchTarget),
            ) {
                Text(text = label)
            }
        }
    }
}

@Composable
internal fun WholeDevice(device: DeviceUsage) {
    val wifi = usageText(device.wifi.totalBytes)
    val mobile = usageText(device.mobile.totalBytes)
    val spoken = stringResource(R.string.feature_traffic_whole_device_spoken, wifi.spoken, mobile.spoken)
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        UsageSegments(
            segments = listOf(
                stringResource(R.string.feature_traffic_segment_wifi, wifi.text),
                stringResource(R.string.feature_traffic_segment_mobile, mobile.text),
            ),
            style = MaterialTheme.typography.bodyLarge,
            lead = stringResource(R.string.feature_traffic_whole_device_label),
        )
        Text(
            text = stringResource(R.string.feature_traffic_whole_device_supporting),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One app or label row (App usage and Usage history). Not clickable. TalkBack reads it as one item. Icons identify,
 * never judge. A [RowTitle.Package] is named through [loadLabel]: the package name while loading, then the app's
 * label, or "<package> (removed)" if it is no longer installed.
 */
@Composable
internal fun UsageRowItem(
    row: AppUsageRowUi,
    loadIcon: suspend (String, Int) -> ImageBitmap?,
    loadLabel: suspend (String) -> String? = { null },
) {
    val title = when (val title = row.title) {
        is RowTitle.Name -> title.name

        is RowTitle.Label -> stringResource(title.id)

        is RowTitle.Package -> {
            val removed = stringResource(R.string.feature_traffic_history_removed_package, title.packageName)
            val resolved by produceState(initialValue = title.packageName, title.packageName) {
                value = loadLabel(title.packageName) ?: removed
            }
            resolved
        }
    }
    val total = usageText(row.totalBytes)
    val wifi = usageText(row.wifiBytes)
    val mobile = usageText(row.mobileBytes)
    val foreground = usageText(row.foregroundBytes)
    val background = usageText(row.backgroundBytes)
    val spoken = stringResource(
        R.string.feature_traffic_row_spoken,
        title,
        total.spoken,
        wifi.spoken,
        mobile.spoken,
        foreground.spoken,
        background.spoken,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppIcon(row.packageName, loadIcon)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            UsageSegments(
                segments = listOf(
                    stringResource(R.string.feature_traffic_segment_wifi, wifi.text),
                    stringResource(R.string.feature_traffic_segment_mobile, mobile.text),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            UsageSegments(
                segments = listOf(
                    stringResource(R.string.feature_traffic_segment_foreground, foreground.text),
                    stringResource(R.string.feature_traffic_segment_background, background.text),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(text = total.text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Test tag of a [UsageSegments] line. */
internal const val USAGE_SEGMENTS_TAG: String = "usageSegments"

/** The gap between two segments, as a share of the font size (about a space). */
private const val SEGMENT_GAP_EM = 0.28f

/**
 * V0.96 step 5: a usage line as segments ("Wi-Fi 280 MB", "Mobile data 30 MB"), each but the last followed by " ·", in
 * a [FlowRow]: a segment that doesn't fit moves whole to the next line, and one wider than the line wraps at its own
 * spaces (the amount keeps its no-break space between number and unit, UX-01). The separator is joined to the end of
 * its segment by a no-break space, so it never starts a line. [lead] ("Whole device:") comes first, without a
 * separator. What TalkBack reads is set by the caller (one description per row, unchanged).
 */
@Composable
internal fun UsageSegments(
    segments: List<String>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    lead: String? = null,
) {
    val gap = with(LocalDensity.current) { style.fontSize.toDp() } * SEGMENT_GAP_EM
    FlowRow(modifier = modifier.testTag(USAGE_SEGMENTS_TAG), horizontalArrangement = Arrangement.spacedBy(gap)) {
        lead?.let { Text(text = it, style = style) }
        segments.forEachIndexed { index, segment ->
            val text = if (index < segments.lastIndex) {
                stringResource(R.string.feature_traffic_segment_followed, segment)
            } else {
                segment
            }
            Text(text = text, style = style)
        }
    }
}

@Composable
private fun AppIcon(packageName: String?, loadIcon: suspend (String, Int) -> ImageBitmap?) {
    val sizePx = with(LocalDensity.current) { IconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx) {
        value = packageName?.let { loadIcon(it, sizePx) }
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(IconSize))
    } else {
        Icon(
            painter = painterResource(NetMeterIcons.App),
            contentDescription = null,
            modifier = Modifier
                .size(IconSize)
                .padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun AppUsageScreenPreview() {
    NetMeterTheme {
        AppUsageScreen(
            uiState = AppUsageUiState(
                range = UsageRange.TODAY,
                content = AppUsageContent.Content(
                    device = DeviceUsage(
                        wifi = ByteCounts(1_200_000_000, 80_000_000),
                        mobile = ByteCounts(240_000_000, 5_000_000),
                    ),
                    rows = listOf(
                        AppUsageRowUi(
                            "app:browser",
                            RowTitle.Name("Browser"),
                            null,
                            312_000_000,
                            280_000_000,
                            32_000_000,
                            290_000_000,
                            22_000_000,
                        ),
                        AppUsageRowUi(
                            "system",
                            RowTitle.Label(R.string.feature_traffic_identity_system_component),
                            null,
                            4_000_000,
                            4_000_000,
                            0,
                            0,
                            4_000_000,
                        ),
                    ),
                ),
            ),
            onNavigateUp = {},
            onRefresh = {},
            onRangeSelected = {},
            onSetUpUsageAccess = {},
            loadIcon = { _, _ -> null },
        )
    }
}
