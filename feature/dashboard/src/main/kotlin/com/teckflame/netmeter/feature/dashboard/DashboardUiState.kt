package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.ProductArea

/** UI state of the dashboard (FR-DASH-003). */
sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    /**
     * [productAreas] are in display order and carry product metadata only. [networkSummary] is the Network card's
     * summary from real network data (FR-DASH-005); `null` until the first network status arrives. [trafficSummary]
     * is the Traffic card's live rate (FR-DASH-006); `null` until sampling starts or if it cannot be read.
     * [appSecuritySummary] is the App Security card's summary from the last scan of this process (V0.5, OD-047).
     * [networkSecuritySummary] is the Network Security card's summary from the screen's last check in this process
     * (V0.6). [securityAlertsSummary] is the Security Alerts card's counts from the last checks of this process
     * (V0.7). [privacyCardFull] (V0.96 UX-07): the full privacy card (the first launch, and after Delete all data),
     * otherwise the one-line row.
     */
    data class Content(
        val productAreas: List<ProductArea>,
        val networkSummary: NetworkCardSummary? = null,
        val trafficSummary: TrafficCardSummary? = null,
        val appSecuritySummary: AppSecurityCardSummary = AppSecurityCardSummary.NotChecked,
        val networkSecuritySummary: NetworkSecurityCardSummary = NetworkSecurityCardSummary.NotChecked,
        val securityAlertsSummary: SecurityAlertsCardSummary = SecurityAlertsCardSummary.NotChecked,
        val privacyCardFull: Boolean = true,
    ) : DashboardUiState

    data object Error : DashboardUiState
}
