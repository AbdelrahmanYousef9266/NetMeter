package com.teckflame.netmeter.feature.networksecurity

import android.provider.Settings
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Step 7b (reviewer decision): a network finding's "Open Wi-Fi settings" falls back to Android's network settings,
 * then the main Settings page, and never to NetMeter's own App info.
 */
class SettingsLinkTest {
    private val wifi = UserAction.WIFI_SETTINGS.links()

    @Test
    fun wifiSettingsThenNetworkSettingsThenMainSettings() {
        assertEquals(
            listOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS),
            wifi.map { it.action },
        )
    }

    @Test
    fun neverAnAppInfoPage() {
        UserAction.entries.flatMap { it.links() }.forEach { link ->
            assertFalse(link.action, link.action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
    }

    @Test
    fun opensTheFirstPageThatOpensAndStopsThere() {
        val tried = mutableListOf<String>()
        val opened = openFirst(wifi) { link ->
            tried += link.action
            link.action == Settings.ACTION_WIRELESS_SETTINGS
        }
        assertTrue(opened)
        assertEquals(listOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS), tried)
    }

    @Test
    fun fallsBackToMainSettings() {
        val tried = mutableListOf<String>()
        val opened = openFirst(wifi) { link ->
            tried += link.action
            link.action == Settings.ACTION_SETTINGS
        }
        assertTrue(opened)
        assertEquals(wifi.map { it.action }, tried)
    }

    @Test
    fun falseWhenNothingOpens() {
        assertFalse(openFirst(wifi) { false })
    }
}
