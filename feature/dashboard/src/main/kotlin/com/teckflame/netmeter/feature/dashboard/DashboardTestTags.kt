package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.ProductAreaId

/** Test tags of the dashboard (UI-SCR-001). Public so `:app` instrumented tests can find dashboard nodes. */
object DashboardTestTags {
    /** The scrollable list holding the privacy banner and the product area cards. */
    const val LIST: String = "dashboardList"

    /** The card of the product area [id]. */
    fun productAreaCard(id: ProductAreaId): String = "productAreaCard:${id.name}"
}
