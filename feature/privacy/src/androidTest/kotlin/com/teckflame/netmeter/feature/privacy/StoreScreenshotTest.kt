package com.teckflame.netmeter.feature.privacy

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.teckflame.netmeter.feature.privacy.PrivacyFixtures.view
import com.teckflame.netmeter.testing.screenshot.ScreenshotRule
import com.teckflame.netmeter.testing.screenshot.Shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * V0.96 step 7 (TC-V096-016): the Play store screenshot of Privacy Monitor's overview (`store-05-privacy`, API 37,
 * light, 100 %): each capability with its number of apps (the module's fixture; the overview names no app).
 * [ScreenshotRule.captureStore].
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule
    val screenshots = ScreenshotRule()

    @Test
    fun storeScreenshots() {
        val overview = view.toOverview(SDK_INT)
        screenshots.captureStore(
            listOf(
                Shot("store-05-privacy", scroll = false, dialog = false) {
                    PrivacyScreen(
                        // The checks card as after the first visit (collapsed, UX-06): the capabilities come first.
                        PrivacyUiState(ScanContent.Result(overview, ScanProgress()), limitsExpanded = false),
                        {},
                        {},
                        {},
                        {},
                    )
                },
            ),
        )
    }

    private companion object {
        const val SDK_INT = 37
    }
}
