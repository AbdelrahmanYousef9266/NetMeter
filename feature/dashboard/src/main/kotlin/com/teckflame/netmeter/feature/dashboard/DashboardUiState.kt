package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.ProductArea

/** UI state of the dashboard (FR-DASH-003). */
sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    /**
     * [productAreas] are in display order and carry product metadata only. [networkSummary] is the Network card's
     * summary from real network data (FR-DASH-005); `null` until the first network status arrives.
     */
    data class Content(val productAreas: List<ProductArea>, val networkSummary: NetworkCardSummary? = null) :
        DashboardUiState

    data object Error : DashboardUiState
}
