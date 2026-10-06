package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId

/** Display resources for a product area (UI-SCR-001). Icons identify the area, never a status. */
internal data class ProductAreaPresentation(
    @param:StringRes val name: Int,
    @param:StringRes val description: Int,
    @param:DrawableRes val icon: Int,
)

/** Maps each product area to its display resources. Pure mapping, no logic beyond the lookup. */
internal fun ProductAreaId.presentation(): ProductAreaPresentation = when (this) {
    ProductAreaId.NETWORK -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_network_name,
        description = R.string.feature_dashboard_area_network_description,
        icon = NetMeterIcons.Network,
    )

    ProductAreaId.TRAFFIC -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_traffic_name,
        description = R.string.feature_dashboard_area_traffic_description,
        icon = NetMeterIcons.Traffic,
    )

    ProductAreaId.APP_SECURITY -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_app_security_name,
        description = R.string.feature_dashboard_area_app_security_description,
        icon = NetMeterIcons.AppSecurity,
    )

    ProductAreaId.NETWORK_SECURITY -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_network_security_name,
        description = R.string.feature_dashboard_area_network_security_description,
        icon = NetMeterIcons.NetworkSecurity,
    )

    ProductAreaId.PRIVACY_MONITOR -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_privacy_monitor_name,
        description = R.string.feature_dashboard_area_privacy_monitor_description,
        icon = NetMeterIcons.PrivacyMonitor,
    )

    ProductAreaId.SECURITY_ALERTS -> ProductAreaPresentation(
        name = R.string.feature_dashboard_area_security_alerts_name,
        description = R.string.feature_dashboard_area_security_alerts_description,
        icon = NetMeterIcons.SecurityAlerts,
    )
}

/** Resolves a string resource with optional format arguments, like `Resources.getString(id, args)`. */
internal fun interface StringResolver {
    fun get(@StringRes id: Int, vararg args: Any): String
}

/**
 * The single TalkBack description of a product area card (UI-SCR-001), for example
 * "Traffic. Live data rates and per-app data usage. Planned for version 0.3." or, for an available area with a
 * summary, "Network. Connection type, IP and DNS details, and Wi-Fi signal. Wi-Fi. Internet access verified."
 * Area descriptions already end with a period, so the format strings do not add one after them.
 * [summaryParts] are already resolved and have no trailing period. [spokenSummary], when given, replaces them for
 * TalkBack and carries its own punctuation, for example the Traffic card's "Download 1.2 megabytes per second,
 * upload 80 kilobytes per second." (UI-SCR-001 V0.3).
 */
internal fun ProductArea.accessibilityDescription(
    strings: StringResolver,
    summaryParts: List<String> = emptyList(),
    spokenSummary: String? = null,
): String {
    val presentation = id.presentation()
    val name = strings.get(presentation.name)
    val description = strings.get(presentation.description)
    return when (val availability = availability) {
        is Availability.Planned -> strings.get(
            R.string.feature_dashboard_card_planned_a11y,
            name,
            description,
            availability.targetVersion.toString(),
        )

        Availability.Available -> (
            listOf(strings.get(R.string.feature_dashboard_card_available_a11y, name, description)) +
                (spokenSummary?.let(::listOf) ?: summaryParts.map { "$it." })
            ).joinToString(" ")
    }
}
