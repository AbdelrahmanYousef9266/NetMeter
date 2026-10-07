package com.teckflame.netmeter.core.data.source

import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.ReleaseVersion
import javax.inject.Inject

/**
 * Static product metadata for the dashboard (FR-DASH-001, FR-DASH-002, FR-DASH-005).
 *
 * Target versions follow the Development Roadmap and the UI/UX specification (UI-SCR-001).
 * From V0.2 the Network area is Available, and from V0.3 the Traffic area (FR-DASH-006); the others stay
 * Planned. This is product information, not
 * monitoring output.
 * It has no platform dependency, so it has no interface (Component Architecture, interfaces policy).
 */
class StaticProductAreaSource @Inject constructor() {
    fun productAreas(): List<ProductArea> = listOf(
        ProductArea(ProductAreaId.NETWORK, Availability.Available),
        ProductArea(ProductAreaId.TRAFFIC, Availability.Available),
        planned(ProductAreaId.APP_SECURITY, minor = 5),
        planned(ProductAreaId.NETWORK_SECURITY, minor = 6),
        planned(ProductAreaId.PRIVACY_MONITOR, minor = 5),
        planned(ProductAreaId.SECURITY_ALERTS, minor = 7),
    )

    private fun planned(id: ProductAreaId, minor: Int) =
        ProductArea(id, Availability.Planned(ReleaseVersion(major = 0, minor = minor)))
}
