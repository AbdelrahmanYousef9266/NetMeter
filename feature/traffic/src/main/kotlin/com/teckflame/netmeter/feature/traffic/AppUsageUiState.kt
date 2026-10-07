package com.teckflame.netmeter.feature.traffic

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageRow
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange

/** UI state of the App usage screen (UI-SCR-021). The range selector is shown in every state. */
internal data class AppUsageUiState(val range: UsageRange = UsageRange.TODAY, val content: AppUsageContent)

internal sealed interface AppUsageContent {
    data object Loading : AppUsageContent

    /** Usage Access not granted or revoked: "Per-app data usage needs Usage Access." with "Set up". */
    data object NotGranted : AppUsageContent

    data object Error : AppUsageContent

    /** [rows] empty: "No data usage recorded for this period." [device] null: no header. */
    data class Content(val device: DeviceUsage?, val rows: List<AppUsageRowUi>) : AppUsageContent
}

/**
 * One row. [title] is the app name, or a label resource for rows NetMeter cannot name (FR-TRAFFIC-009). [packageName]
 * is set only for named apps, for their icon. Byte values are totals (download + upload).
 */
internal data class AppUsageRowUi(
    val key: String,
    val title: RowTitle,
    val packageName: String?,
    val totalBytes: Long,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val foregroundBytes: Long,
    val backgroundBytes: Long,
)

internal sealed interface RowTitle {
    data class Name(val name: String) : RowTitle

    data class Label(@param:StringRes val id: Int) : RowTitle

    /** A stored package (Usage history): the current label is looked up when shown; "(removed)" if uninstalled. */
    data class Package(val packageName: String) : RowTitle
}

/** Maps a use-case result to screen content. Pure, JVM-tested. */
internal fun AppUsageResult.toContent(): AppUsageContent = when (this) {
    AppUsageResult.NotGranted -> AppUsageContent.NotGranted

    AppUsageResult.Unavailable -> AppUsageContent.Error

    is AppUsageResult.Report -> AppUsageContent.Content(
        device = (device as? Fact.Known)?.value,
        rows = rows.map { it.toUi() },
    )
}

internal fun AppUsageRow.toUi(): AppUsageRowUi {
    val (key, title, packageName) = when (val identity = identity) {
        is AppIdentity.App -> Triple("app:${identity.packageName}", RowTitle.Name(identity.label), identity.packageName)

        AppIdentity.SystemComponent ->
            Triple("system", RowTitle.Label(R.string.feature_traffic_identity_system_component), null)

        AppIdentity.RemovedApp -> Triple("removed", RowTitle.Label(R.string.feature_traffic_identity_removed_app), null)

        AppIdentity.Tethering -> Triple("tethering", RowTitle.Label(R.string.feature_traffic_identity_tethering), null)

        AppIdentity.NotVisible ->
            Triple("notVisible", RowTitle.Label(R.string.feature_traffic_identity_not_visible), null)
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
