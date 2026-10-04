package com.teckflame.netmeter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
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

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun repositoryBindingIsTheDataLayerImplementation() {
        assertTrue(dashboardRepository::class.qualifiedName!!.startsWith("com.teckflame.netmeter.core.data."))
    }

    @Test
    fun dashboardViewModelIsInjectedAndRendersProductAreas() {
        composeRule.onNodeWithContentDescription(
            "Network. Connection type, IP and DNS details, and Wi-Fi signal. Planned for version 0.2.",
        ).assertIsDisplayed()
    }
}
