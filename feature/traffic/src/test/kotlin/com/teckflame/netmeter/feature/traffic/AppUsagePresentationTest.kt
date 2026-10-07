package com.teckflame.netmeter.feature.traffic

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageRow
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** TC-V03-007 (FR-TRAFFIC-003, -004, -009): use-case results become rows with honest labels. */
class AppUsagePresentationTest {
    private val split = UsageSplit(
        wifiForeground = ByteCounts(100, 10),
        wifiBackground = ByteCounts(20, 2),
        mobileForeground = ByteCounts(5, 0),
        mobileBackground = ByteCounts(1, 0),
    )

    @Test
    fun namedAppKeepsItsNameAndPackage() {
        val row = AppUsageRow(AppIdentity.App("com.example.maps", "Maps"), split, uidCount = 1).toUi()

        assertEquals(RowTitle.Name("Maps"), row.title)
        assertEquals("com.example.maps", row.packageName)
        assertEquals(138L, row.totalBytes)
        assertEquals(132L, row.wifiBytes)
        assertEquals(6L, row.mobileBytes)
        assertEquals(115L, row.foregroundBytes)
        assertEquals(23L, row.backgroundBytes)
    }

    @Test
    fun categoriesGetTheSpecLabelsAndNoPackage() {
        val labels = mapOf(
            AppIdentity.SystemComponent to R.string.feature_traffic_identity_system_component,
            AppIdentity.RemovedApp to R.string.feature_traffic_identity_removed_app,
            AppIdentity.Tethering to R.string.feature_traffic_identity_tethering,
            AppIdentity.NotVisible to R.string.feature_traffic_identity_not_visible,
        )
        labels.forEach { (identity, label) ->
            val row = AppUsageRow(identity, split, uidCount = 3).toUi()
            assertEquals(identity.toString(), RowTitle.Label(label), row.title)
            assertNull(row.packageName)
        }
    }

    @Test
    fun resultsMapToContent() {
        val interval = TimeInterval(Instant.EPOCH, Instant.EPOCH)
        val device = DeviceUsage(ByteCounts(10, 1), ByteCounts(2, 0))

        assertEquals(AppUsageContent.NotGranted, AppUsageResult.NotGranted.toContent())
        assertEquals(AppUsageContent.Error, AppUsageResult.Unavailable.toContent())
        assertEquals(
            AppUsageContent.Content(device = device, rows = emptyList()),
            AppUsageResult.Report(UsageRange.TODAY, interval, emptyList(), Fact.Known(device)).toContent(),
        )
        assertEquals(
            AppUsageContent.Content(device = null, rows = emptyList()),
            AppUsageResult.Report(
                UsageRange.TODAY,
                interval,
                emptyList(),
                Fact.Unavailable(UnavailableReason.NotProvided),
            ).toContent(),
        )
    }
}
