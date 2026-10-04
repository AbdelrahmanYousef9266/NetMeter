package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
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
