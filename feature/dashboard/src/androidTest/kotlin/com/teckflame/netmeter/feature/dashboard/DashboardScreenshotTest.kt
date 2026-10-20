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
 * V0.95 step 7 (TC-V095-009; W-002 TC-V01-023, W-V03-001, W-V05-001, W-V06-001, W-V07-001, W-V09-001): the dashboard
 * with every card available and its summary (Network, the Traffic rate, App Security's counts, Network Security's
 * last check, Security Alerts' counts with "New since your last visit"), and its error state. [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class DashboardScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    private val content = DashboardUiState.Content(
        productAreas = ProductAreaId.entries.map { ProductArea(it, Availability.Available) },
        networkSummary = NetworkCardSummary(
            listOf(R.string.feature_dashboard_network_wifi, R.string.feature_dashboard_network_internet_verified),
        ),
        trafficSummary = TrafficCardSummary.Live(downloadBytesPerSecond = 1_200_000.0, uploadBytesPerSecond = 80_000.0),
        appSecuritySummary = AppSecurityCardSummary.Counts(reviewRecommended = 1, forYourInformation = 2, marked = 1),
        networkSecuritySummary = NetworkSecurityCardSummary.LastCheck(onWifi = true, findings = 1),
        securityAlertsSummary = SecurityAlertsCardSummary.Counts(
            reviewRecommended = 1,
            forYourInformation = 3,
            marked = 1,
            newSinceLastVisit = 2,
        ),
    )

    @Test
    fun screenshots() {
        screenshots.capture(
            "dashboard",
            listOf(
                Shot("content") { DashboardScreen(uiState = content, onOpenSettings = {}, onRetry = {}) },
                Shot("error") { DashboardScreen(uiState = DashboardUiState.Error, onOpenSettings = {}, onRetry = {}) },
            ),
        )
    }
}
