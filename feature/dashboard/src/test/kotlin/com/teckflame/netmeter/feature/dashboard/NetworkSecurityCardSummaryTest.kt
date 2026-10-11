package com.teckflame.netmeter.feature.dashboard

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.networksecurity.NetworkSecurityRules
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** TC-V06-007 (UI-SCR-001 V0.6): the Network Security card's lines, from the screen's last check only. */
class NetworkSecurityCardSummaryTest {
    private fun summary(snapshot: NetworkSecuritySnapshot) = NetworkSecurityCardSummary.of(
        NetworkSecurityCheck(snapshot, NetworkSecurityRules.evaluate(snapshot, Instant.EPOCH)),
    )

    @Test
    fun beforeTheFirstCheckItSaysWhatItChecks() {
        assertEquals(NetworkSecurityCardSummary.NotChecked, NetworkSecurityCardSummary.of(null))
        assertEquals(
            listOf(NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_not_checked)),
            NetworkSecurityCardSummary.NotChecked.parts(),
        )
    }

    @Test
    fun wifiWithoutFindings() {
        assertEquals(
            listOf(
                NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_wifi),
                NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_no_findings),
            ),
            summary(NetworkSecurityTestData.homeWifi).parts(),
        )
    }

    @Test
    fun wifiWithFindingsCountsThem() {
        // An open network that asks to sign in: NS-01 and NS-03.
        assertEquals(
            listOf(
                NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_wifi),
                NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_info, 2),
            ),
            summary(NetworkSecurityTestData.signInWifi).parts(),
        )
    }

    @Test
    fun notOnWifi() {
        listOf(NetworkSecurityTestData.mobileData, NetworkSecurityTestData.noNetwork).forEach {
            assertEquals(
                listOf(NetworkSecurityCardSummary.Part(R.string.feature_dashboard_network_security_last_not_wifi)),
                summary(it).parts(),
            )
        }
    }
}
