package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.ProductArea

/** UI state of the dashboard (FR-DASH-003). */
sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    /** [productAreas] are in display order. They carry product metadata only, never monitoring results. */
    data class Content(val productAreas: List<ProductArea>) : DashboardUiState

    data object Error : DashboardUiState
}
