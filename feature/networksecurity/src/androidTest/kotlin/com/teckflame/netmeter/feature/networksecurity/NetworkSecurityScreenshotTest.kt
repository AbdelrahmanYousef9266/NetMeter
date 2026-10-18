package com.teckflame.netmeter.feature.networksecurity

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.feature.networksecurity.NetworkSecurityFixtures.state
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.95 step 7 (TC-V095-009; W-V06-001): Network Security on a Wi-Fi network with findings (every finding expanded to
 * its detail sections), on a network without findings, and when not on Wi-Fi. Test data only (no network name or
 * address exists in it). [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class NetworkSecurityScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun screenshots() {
        screenshots.capture(
            "networksecurity",
            listOf(
                Shot("findings") {
                    NetworkSecurityScreen(
                        state(NetworkSecurityFixtures.open, expanded = setOf("NS-01", "NS-03", "NS-04")),
                        NetworkSecurityActions(),
                    )
                },
                Shot("no-findings") {
                    NetworkSecurityScreen(state(NetworkSecurityFixtures.home), NetworkSecurityActions())
                },
                Shot("not-on-wifi") {
                    NetworkSecurityScreen(state(NetworkSecurityFixtures.mobileData), NetworkSecurityActions())
                },
            ),
        )
    }
}
