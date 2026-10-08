package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.HistoryCopyStatus
import com.teckflame.netmeter.core.domain.model.history.HistoryPeriod
import com.teckflame.netmeter.core.domain.model.history.HistoryReport
import com.teckflame.netmeter.core.domain.model.history.HistoryRow
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import java.time.LocalDate

/**
 * UI state of the Usage history screen (UI-SCR-022). The period selector is shown in every state.
 *
 * @property copyStatus null until Usage Access has been checked; [HistoryCopyStatus.Stopped] shows the note.
 */
internal data class UsageHistoryUiState(
    val period: HistoryPeriod = HistoryPeriod.DAY,
    val content: UsageHistoryContent = UsageHistoryContent.Loading,
    val copyStatus: HistoryCopyStatus? = null,
)

internal sealed interface UsageHistoryContent {
    data object Loading : UsageHistoryContent

    data object Error : UsageHistoryContent

    /** Nothing stored at all yet. */
    data object NoHistoryYet : UsageHistoryContent

    /**
     * One period, `[from, toExclusive)`. [rows] empty and [hasData] false: "No data recorded for this period."
     * [canGoBack]: an earlier period can hold stored days. [canGoForward]: a later period can (never past yesterday).
     */
    data class Report(
        val from: LocalDate,
        val toExclusive: LocalDate,
        val device: DeviceUsage,
        val rows: List<AppUsageRowUi>,
        val hasData: Boolean,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
    ) : UsageHistoryContent
}

/**
 * Maps a report to screen content. Pure, JVM-tested. [yesterday] is the last day that can be stored (today never
 * is), so the period containing it is the latest one.
 */
internal fun HistoryReport.toContent(yesterday: LocalDate): UsageHistoryContent {
    val first = firstStoredDay ?: return UsageHistoryContent.NoHistoryYet
    return UsageHistoryContent.Report(
        from = from,
        toExclusive = toExclusive,
        device = DeviceUsage(wifi = wifi, mobile = mobile),
        rows = rows.map { it.toUi() },
        hasData = daysWithData > 0,
        canGoBack = from.isAfter(first),
        canGoForward = !toExclusive.isAfter(yesterday),
    )
}

internal fun HistoryRow.toUi(): AppUsageRowUi {
    val (key, title, packageName) = when (val app = app) {
        is AppKey.Package -> Triple("pkg:${app.packageName}", RowTitle.Package(app.packageName), app.packageName)
        is AppKey.Category -> Triple("cat:${app.category.name}", RowTitle.Label(app.category.label()), null)
    }
    return AppUsageRowUi(
        key = key,
        title = title,
        packageName = packageName,
        totalBytes = usage.total.totalBytes,
        wifiBytes = usage.wifi.totalBytes,
        mobileBytes = usage.mobile.totalBytes,
        foregroundBytes = usage.foreground.totalBytes,
        backgroundBytes = usage.background.totalBytes,
    )
}

/** The same honest labels as on App usage (FR-TRAFFIC-009). */
internal fun AppCategory.label(): Int = when (this) {
    AppCategory.SYSTEM_COMPONENT -> R.string.feature_traffic_identity_system_component
    AppCategory.REMOVED_APP -> R.string.feature_traffic_identity_removed_app
    AppCategory.TETHERING -> R.string.feature_traffic_identity_tethering
    AppCategory.NOT_VISIBLE -> R.string.feature_traffic_identity_not_visible
}
