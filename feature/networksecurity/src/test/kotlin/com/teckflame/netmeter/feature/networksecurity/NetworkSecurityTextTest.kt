package com.teckflame.netmeter.feature.networksecurity

import android.provider.Settings
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import com.teckflame.netmeter.core.findingui.network.labelRes
import com.teckflame.netmeter.core.findingui.network.textRes
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import com.teckflame.netmeter.core.designsystem.R as DesignR
import com.teckflame.netmeter.core.findingui.R as FindingR

/**
 * TC-V06-006 JVM part (UI-SCR-050; OD-058, OD-064, OD-065): every security type and Private DNS status has its
 * words, every output of rules NS-01..NS-04 has a title, summary, why, what it doesn't show, and at least one action,
 * and nothing but Wi-Fi shows facts or findings.
 */
class NetworkSecurityTextTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")

    private fun check(snapshot: NetworkSecuritySnapshot) =
        NetworkSecurityCheck(snapshot, TestFindingRules.network.evaluate(snapshot, at))

    private fun wifi(snapshot: NetworkSecuritySnapshot) = check(snapshot).toContent() as NetworkSecurityContent.Wifi

    @Test
    fun everySecurityTypeHasItsOwnLabel() {
        val labels = WifiSecurity.entries.map { it.textRes() }
        assertEquals("one label per type", WifiSecurity.entries.size, labels.toSet().size)
        // OD-064: PSK is WPA/WPA2 with a password, never "WPA2"; SAE, OWE as Android's settings name them.
        assertEquals(FindingR.string.feature_networksecurity_type_wpa_personal, WifiSecurity.WPA_PERSONAL.textRes())
        assertEquals(FindingR.string.feature_networksecurity_type_wpa3_personal, WifiSecurity.WPA3_PERSONAL.textRes())
        assertEquals(FindingR.string.feature_networksecurity_type_enhanced_open, WifiSecurity.ENHANCED_OPEN.textRes())
    }

    @Test
    fun securityTypeRowForEveryValue() {
        NetworkSecurityTestData.allSecurityTypes.forEach { type ->
            val row = securityRow(type)
            assertEquals(R.string.feature_networksecurity_label_security, row.label)
            when (type) {
                is Fact.Known -> assertEquals(type.value.textRes(), row.value)

                is Fact.Unavailable -> assertTrue(
                    row.value == R.string.feature_networksecurity_type_not_available ||
                        row.value == R.string.feature_networksecurity_not_reported,
                )
            }
        }
        val older = securityRow(NetworkSecurityTestData.olderAndroidWifi.securityType)
        assertEquals(R.string.feature_networksecurity_type_not_available, older.value)
        assertEquals("one line why", R.string.feature_networksecurity_type_not_available_why, older.note)
        val unknown = securityRow(NetworkSecurityTestData.unknownTypeWifi.securityType)
        assertEquals(R.string.feature_networksecurity_not_reported, unknown.value)
        assertNull(unknown.note)
    }

    @Test
    fun privateDnsFollowsOd065() {
        assertEquals(
            mapOf(
                PrivateDnsStatus.IN_USE_PROVIDER_SET to R.string.feature_networksecurity_private_dns_provider,
                PrivateDnsStatus.IN_USE_AUTOMATIC to R.string.feature_networksecurity_private_dns_automatic,
                PrivateDnsStatus.NOT_IN_USE to R.string.feature_networksecurity_private_dns_not_in_use,
                PrivateDnsStatus.NOT_AVAILABLE to R.string.feature_networksecurity_not_reported,
            ),
            PrivateDnsStatus.entries.associateWith { it.textRes() },
        )
    }

    @Test
    fun homeWifiFactsInOrderWithoutFindings() {
        val content = wifi(NetworkSecurityTestData.homeWifi)
        assertEquals(
            listOf(
                FactRow(
                    R.string.feature_networksecurity_label_security,
                    FindingR.string.feature_networksecurity_type_wpa_personal,
                ),
                FactRow(
                    R.string.feature_networksecurity_label_internet,
                    R.string.feature_networksecurity_internet_verified,
                ),
                FactRow(
                    R.string.feature_networksecurity_label_sign_in,
                    R.string.feature_networksecurity_sign_in_not_needed,
                ),
                FactRow(
                    R.string.feature_networksecurity_label_private_dns,
                    R.string.feature_networksecurity_private_dns_not_in_use,
                ),
                FactRow(R.string.feature_networksecurity_label_proxy, R.string.feature_networksecurity_proxy_not_set),
            ),
            content.facts,
        )
        assertTrue(content.findings.isEmpty())
    }

    @Test
    fun theProxyRowLinksToTheNetworkScreenOnlyWhenSet() {
        val proxy = wifi(NetworkSecurityTestData.proxyWifi).facts.last()
        assertEquals(R.string.feature_networksecurity_proxy_set, proxy.value)
        assertTrue(proxy.opensNetwork)
        assertFalse(wifi(NetworkSecurityTestData.homeWifi).facts.last().opensNetwork)
    }

    @Test
    fun signInAndUnverifiedInternet() {
        val facts = wifi(NetworkSecurityTestData.signInWifi).facts
        assertEquals(R.string.feature_networksecurity_internet_not_verified, facts[1].value)
        assertEquals(R.string.feature_networksecurity_sign_in_needed, facts[2].value)
    }

    @Test
    fun notOnWifiShowsNoFactsOrFindings() {
        assertEquals(
            NetworkSecurityContent.NotOnWifi(noNetwork = false),
            check(NetworkSecurityTestData.mobileData).toContent(),
        )
        assertEquals(
            NetworkSecurityContent.NotOnWifi(noNetwork = true),
            check(NetworkSecurityTestData.noNetwork).toContent(),
        )
    }

    @Test
    fun everyRuleOutputHasWordsAndAnAction() {
        val seen = mutableSetOf<String>()
        NetworkSecurityTestData.allSnapshots.forEach { snapshot ->
            val result = check(snapshot)
            val content = result.toContent()
            if (content !is NetworkSecurityContent.Wifi) return@forEach
            assertEquals("no finding dropped for want of words", result.findings.size, content.findings.size)
            content.findings.forEach { item ->
                seen += item.ruleId
                assertEquals(FindingR.string.feature_networksecurity_label_informational, item.label)
                assertEquals(FindingR.string.feature_networksecurity_why_network_setting, item.why)
                assertTrue("at least one action: ${item.ruleId}", item.actions.isNotEmpty())
                item.actions.forEach { action ->
                    assertNotNull(action.labelRes())
                    assertEquals(Settings.ACTION_SETTINGS, action.links().last().action)
                }
                assertEquals(1, item.evidence.size)
            }
        }
        assertEquals(setOf("NS-01", "NS-02", "NS-03", "NS-04"), seen)
    }

    @Test
    fun eachRuleHasItsOwnText() {
        val items = listOf(
            NetworkSecurityTestData.openWifi,
            NetworkSecurityTestData.wepWifi,
            NetworkSecurityTestData.signInWifi.copy(securityType = Fact.Known(WifiSecurity.WPA_PERSONAL)),
            NetworkSecurityTestData.proxyWifi,
        ).map { wifi(it).findings.single() }
        assertEquals(listOf("NS-01", "NS-02", "NS-03", "NS-04"), items.map { it.ruleId })
        assertEquals(4, items.map { it.title }.toSet().size)
        assertEquals(4, items.map { it.summary }.toSet().size)
        assertEquals(4, items.map { it.doesNotShow }.toSet().size)
        assertEquals(FindingR.string.feature_networksecurity_type_open, items[0].evidence.single().argument)
        assertEquals(FindingR.string.feature_networksecurity_source_wifi_info, items[0].evidence.single().source)
        assertEquals(FindingR.string.feature_networksecurity_evidence_sign_in, items[2].evidence.single().text)
        assertNull(items[2].evidence.single().argument)
        assertEquals(FindingR.string.feature_networksecurity_source_link_properties, items[3].evidence.single().source)
        assertEquals(at, items[3].evidence.single().checkedAt)
    }

    @Test
    fun theWifiActionOpensWifiSettingsFirst() {
        assertEquals(Settings.ACTION_WIFI_SETTINGS, UserAction.WIFI_SETTINGS.links().first().action)
        UserAction.entries.filter { it != UserAction.WIFI_SETTINGS }.forEach { assertNull(it.labelRes()) }
        Classification.entries.filter { it != Classification.INFORMATIONAL }.forEach { assertNull(it.labelRes()) }
    }

    @Test
    fun whatNetMeterChecksHasThisScreensLines() {
        assertEquals(
            listOf(
                R.string.feature_networksecurity_limits_checks,
                R.string.feature_networksecurity_limits_wpa,
                R.string.feature_networksecurity_limits_no_devices,
                DesignR.string.core_designsystem_limits_no_findings,
            ),
            NetworkSecurityLimits,
        )
    }
}
