package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.ProductAreaId

/** Test tags of the dashboard (UI-SCR-001). Public so `:app` instrumented tests can find dashboard nodes. */
object DashboardTestTags {
    /** The scrollable list holding the privacy banner and the product area cards. */
    const val LIST: String = "dashboardList"

    /** V0.96 UX-07: the top line ("New since your last visit ({n})" or "Review recommended ({n})"). */
    const val TOP_SUMMARY: String = "dashboardTopSummary"

    /** The card of the product area [id]. */
    fun productAreaCard(id: ProductAreaId): String = "productAreaCard:${id.name}"
}
