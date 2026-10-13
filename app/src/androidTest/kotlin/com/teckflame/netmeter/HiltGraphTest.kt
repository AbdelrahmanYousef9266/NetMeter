package com.teckflame.netmeter

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
import com.teckflame.netmeter.di.DetectionModule
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

/**
 * TC-V01-028: the real Hilt graph resolves at runtime. The repository binding is injected here, and the
 * dashboard shows content that could only come through ViewModel → use case → repository → source.
 */
@HiltAndroidTest
class HiltGraphTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var dashboardRepository: DashboardRepository

    /** V0.5 (ADR-0015, step 8): the app-scanner repository resolves to the data layer. */
    @Inject
    lateinit var installedAppsRepository: InstalledAppsRepository

    /** V0.5 (OD-046, step 9): the finding-mark repository resolves to the Room implementation. */
    @Inject
    lateinit var findingMarkRepository: FindingMarkRepository

    /** V0.6 (step 6): the Network Security source resolves to the data layer. */
    @Inject
    lateinit var networkSecuritySource: NetworkSecuritySource

    /** V0.7 (step 8): the history port resolves to the data layer. */
    @Inject
    lateinit var backgroundHistorySource: BackgroundHistorySource

    /** V0.7 (step 8): what the use cases do with a finding the engine kept back. */
    @Inject
    lateinit var rejectionPolicy: RejectionPolicy

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun repositoryBindingIsTheDataLayerImplementation() {
        assertTrue(dashboardRepository::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
        assertTrue(installedAppsRepository::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
        assertTrue(findingMarkRepository::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
        assertTrue(networkSecuritySource::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
        assertTrue(backgroundHistorySource::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
    }

    /** V0.7 step 8: a rejection fails fast in the debug build these tests run; a release build drops it. */
    @Test
    fun debugBuildsFailFastOnARejection() {
        assertTrue(BuildConfig.DEBUG)
        assertSame(RejectionPolicy.FailFast, rejectionPolicy)
        assertSame(RejectionPolicy.Drop, DetectionModule.rejectionPolicy(debug = false))
    }

    @Test
    fun dashboardViewModelIsInjectedAndRendersProductAreas() {
        // The dashboard list appears only after the ViewModel has loaded data on the injected I/O
        // dispatcher, which Compose's idling does not track, so wait for the list by its test tag.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }

        // The Network card is a list item; scroll to it so the test does not depend on screen height.
        val networkCardTag = DashboardTestTags.productAreaCard(ProductAreaId.NETWORK)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(networkCardTag))

        composeRule.onNodeWithTag(networkCardTag).assertIsDisplayed()
        // V0.2: the Network card is available. Its summary depends on the device's live network, so only the
        // fixed part of the TalkBack text is checked, and that it is no longer Planned.
        val description = composeRule.onNodeWithTag(networkCardTag).fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description, description.startsWith(NETWORK_CARD_DESCRIPTION_START))
        assertFalse(description, description.contains("Planned"))
    }

    private companion object {
        /** Fixed start of the TalkBack text (UI/UX specification, UI-SCR-001 and section 3a). */
        const val NETWORK_CARD_DESCRIPTION_START = "Network. Connection type, IP and DNS details, and Wi-Fi signal."
    }
}
