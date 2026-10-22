package com.teckflame.netmeter.feature.privacy

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.findingui.app.learningStatus
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.names
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.view
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.95 step 7 (TC-V095-009; W-V05-001, W-V09-001 the learning line): Privacy Monitor (header, "What NetLucid checks",
 * both groups, a capability Android doesn't let NetMeter read, the learning line) and one capability's list of apps
 * with its pre-installed section expanded. Made-up app names ("Name of …"). [ScreenshotRule].
 */
@RunWith(AndroidJUnit4::class)
class PrivacyScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun screenshots() {
        val overview = view.toOverview(SDK_INT).copy(learningStatus = learningStatus(2))
        val accessibility = Capability.Special(SpecialAccess.ACCESSIBILITY)
        screenshots.capture(
            "privacy",
            listOf(
                Shot("overview") {
                    PrivacyScreen(PrivacyUiState(ScanContent.Result(overview, ScanProgress())), {}, {}, {}, {})
                },
                Shot("capability-apps") {
                    CapabilityAppsScreen(
                        uiState = CapabilityAppsUiState(
                            ScanContent.Result(view.appsOf(accessibility), ScanProgress()),
                            true,
                        ),
                        capability = accessibility,
                        actions = CapabilityAppsActions(),
                        lookups = names,
                    )
                },
            ),
        )
    }

    private companion object {
        const val SDK_INT = 36
    }
}
