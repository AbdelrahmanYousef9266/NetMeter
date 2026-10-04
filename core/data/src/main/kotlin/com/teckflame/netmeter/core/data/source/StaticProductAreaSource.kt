package com.teckflame.netmeter.core.data.source

import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import javax.inject.Inject

/**
 * Static product metadata for the V0.1 dashboard (FR-DASH-001, FR-DASH-002).
 *
 * Target versions follow the Development Roadmap and the UI/UX specification (UI-SCR-001).
 * Every area is Planned in V0.1. This is product information, not monitoring output.
 * It has no platform dependency, so it has no interface (Component Architecture, interfaces policy).
 */
class StaticProductAreaSource @Inject constructor() {
    fun productAreas(): List<ProductArea> = listOf(
        planned(ProductAreaId.NETWORK, minor = 2),
        planned(ProductAreaId.TRAFFIC, minor = 3),
        planned(ProductAreaId.APP_SECURITY, minor = 5),
        planned(ProductAreaId.NETWORK_SECURITY, minor = 6),
        planned(ProductAreaId.PRIVACY_MONITOR, minor = 5),
        planned(ProductAreaId.SECURITY_ALERTS, minor = 7),
    )

    private fun planned(id: ProductAreaId, minor: Int) =
        ProductArea(id, Availability.Planned(ReleaseVersion(major = 0, minor = minor)))
}
