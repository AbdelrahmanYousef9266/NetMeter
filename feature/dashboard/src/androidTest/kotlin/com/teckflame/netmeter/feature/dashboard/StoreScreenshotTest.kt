package com.teckflame.netmeter.feature.dashboard

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.Availability
import com.teckflame.netmeter.core.domain.model.ProductArea
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshot of the dashboard (`store-01-dashboard`, API 37, light,
 * 100 %): "New since your last visit (1)" and the full privacy card (the first launch). The counts are the store set's
 * (`StoreFixtures`): App Security and Security Alerts with one "Review recommended" and the alerts' two "For your
 * information"; a secured Wi-Fi network with no network finding. No app name on this screen. [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val content = DashboardUiState.Content(
        productAreas = ProductAreaId.entries.map { ProductArea(it, Availability.Available) },
        networkSummary = NetworkCardSummary(
            listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_internet_verified),
        ),
        trafficSummary = TrafficCardSummary.Live(downloadBytesPerSecond = 1_200_000.0, uploadBytesPerSecond = 80_000.0),
        appSecuritySummary = AppSecurityCardSummary.Counts(reviewRecommended = 1, forYourInformation = 2, marked = 0),
        networkSecuritySummary = NetworkSecurityCardSummary.LastCheck(onWifi = true, findings = 0),
        securityAlertsSummary = SecurityAlertsCardSummary.Counts(
            reviewRecommended = 1,
            forYourInformation = 2,
            marked = 0,
            newSinceLastVisit = 1,
        ),
        privacyCardFull = true,
    )

    @Test
    fun storeScreenshots() {
        screenshots.captureStore(
            listOf(
                Shot("store-01-dashboard", scroll = false, dialog = false) {
                    DashboardScreen(uiState = content, onOpenSettings = {}, onRetry = {})
                },
            ),
        )
    }
}
