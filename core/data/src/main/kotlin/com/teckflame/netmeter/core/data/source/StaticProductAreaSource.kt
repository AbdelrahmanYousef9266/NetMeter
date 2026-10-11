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
 * From V0.2 the Network area is Available, from V0.3 the Traffic area (FR-DASH-006), and from V0.5 App Security
 * and Privacy Monitor (V0.5 build step 11), and from V0.6 Network Security (V0.6 build step 7); Security Alerts
 * stays Planned. This is product information, not monitoring output.
 * It has no platform dependency, so it has no interface (Component Architecture, interfaces policy).
 */
class StaticProductAreaSource @Inject constructor() {
    fun productAreas(): List<ProductArea> = listOf(
        ProductArea(ProductAreaId.NETWORK, Availability.Available),
        ProductArea(ProductAreaId.TRAFFIC, Availability.Available),
        ProductArea(ProductAreaId.APP_SECURITY, Availability.Available),
        ProductArea(ProductAreaId.NETWORK_SECURITY, Availability.Available),
        ProductArea(ProductAreaId.PRIVACY_MONITOR, Availability.Available),
        planned(ProductAreaId.SECURITY_ALERTS, minor = 7),
    )

    private fun planned(id: ProductAreaId, minor: Int) =
        ProductArea(id, Availability.Planned(ReleaseVersion(major = 0, minor = minor)))
}
