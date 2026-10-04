package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductAreaPresentationTest {
    @Test
    fun everyAreaHasDistinctNameDescriptionAndIcon() {
        val presentations = ProductAreaId.entries.map { it.presentation() }

        assertEquals(ProductAreaId.entries.size, presentations.map { it.name }.toSet().size)
        assertEquals(ProductAreaId.entries.size, presentations.map { it.description }.toSet().size)
        assertEquals(ProductAreaId.entries.size, presentations.map { it.icon }.toSet().size)
    }

    @Test
    fun privacyMonitorUsesPrivacyTipIconNotAnEye() {
        assertEquals(NetMeterIcons.PrivacyMonitor, ProductAreaId.PRIVACY_MONITOR.presentation().icon)
    }
}
