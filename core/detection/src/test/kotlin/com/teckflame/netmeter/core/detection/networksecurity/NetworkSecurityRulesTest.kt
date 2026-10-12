package com.teckflame.netmeter.core.detection.networksecurity

import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.FindingViolation
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * TC-V06-001, -002, -004 (FR-NETSEC-001, -002, -004; OD-058, OD-059, OD-064): rules NS-01..NS-04 fire, do not fire,
 * and their boundaries; over every combination of snapshot values nothing is above Informational, every finding has
 * an action, PSK / SAE / OWE / enterprise never make a security-type finding, and unknown or not-available types never
 * make one; the subject identifies no network.
 */
class NetworkSecurityRulesTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")

    private fun rules(snapshot: NetworkSecuritySnapshot): Set<String> =
        NetworkSecurityRules.evaluate(snapshot, at).map { it.ruleId }.toSet()

    private fun finding(snapshot: NetworkSecuritySnapshot, rule: String): Finding =
        NetworkSecurityRules.evaluate(snapshot, at).single { it.ruleId == rule }

    @Test
    fun homeWifiHasNoFindings() {
        // Probe P18/P20 on the owner's home Wi-Fi: WPA/WPA2 (PSK), validated, not captive, no proxy.
        assertEquals(emptySet<String>(), rules(NetworkSecurityTestData.homeWifi))
    }

    @Test
    fun ns01FiresOnlyForAnOpenNetwork() {
        val open = finding(NetworkSecurityTestData.openWifi, "NS-01")
        assertEquals(EvidenceKind.WIFI_SECURITY_TYPE, open.evidence.single().kind)
        assertEquals(EvidenceSource.WIFI_INFO, open.evidence.single().source)
        assertEquals(mapOf("securityType" to "OPEN"), open.evidence.single().detail)
        assertEquals(setOf("NS-01"), rules(NetworkSecurityTestData.openWifi))
        // Boundary: Enhanced Open (OWE) is encrypted without a password: a fact, not a finding (plan §4).
        val owe = NetworkSecurityTestData.homeWifi.copy(securityType = Fact.Known(WifiSecurity.ENHANCED_OPEN))
        assertEquals(emptySet<String>(), rules(owe))
    }

    @Test
    fun ns02FiresOnlyForWep() {
        val wep = finding(NetworkSecurityTestData.wepWifi, "NS-02")
        assertEquals(mapOf("securityType" to "WEP"), wep.evidence.single().detail)
        assertEquals(setOf("NS-02"), rules(NetworkSecurityTestData.wepWifi))
        assertFalse("NS-02" in rules(NetworkSecurityTestData.openWifi))
    }

    @Test
    fun ns03FiresWhenTheNetworkAsksToSignIn() {
        val signIn = finding(NetworkSecurityTestData.signInWifi, "NS-03")
        assertEquals(EvidenceKind.CAPTIVE_PORTAL, signIn.evidence.single().kind)
        assertEquals(EvidenceSource.NETWORK_CAPABILITIES, signIn.evidence.single().source)
        // The sign-in fixture is also open: both findings, independently.
        assertEquals(setOf("NS-01", "NS-03"), rules(NetworkSecurityTestData.signInWifi))
        // Signed in: no longer captive, validated.
        val signedIn = NetworkSecurityTestData.signInWifi.copy(captivePortal = false, validated = true)
        assertFalse("NS-03" in rules(signedIn))
    }

    @Test
    fun ns04FiresWhenAProxyIsSetAndKeepsNoHost() {
        val proxy = finding(NetworkSecurityTestData.proxyWifi, "NS-04")
        assertEquals(EvidenceKind.HTTP_PROXY, proxy.evidence.single().kind)
        assertEquals(EvidenceSource.LINK_PROPERTIES, proxy.evidence.single().source)
        assertEquals(mapOf("proxySet" to "true"), proxy.evidence.single().detail)
        assertEquals(emptyMap<String, String>(), proxy.explanation.summary.args)
        assertEquals(setOf("NS-04"), rules(NetworkSecurityTestData.proxyWifi))
    }

    @Test
    fun noFindingsWithoutWifi() {
        assertEquals(emptySet<String>(), rules(NetworkSecurityTestData.mobileData))
        assertEquals(emptySet<String>(), rules(NetworkSecurityTestData.noNetwork))
        // Even when the other fields would fire on Wi-Fi.
        val everything = NetworkSecurityTestData.openWifi.copy(captivePortal = true, proxySet = true)
        NetworkSecurityTransport.entries.filter { it != NetworkSecurityTransport.WIFI }.forEach { transport ->
            assertEquals(emptySet<String>(), rules(everything.copy(transport = transport)))
        }
        assertEquals(setOf("NS-01", "NS-03", "NS-04"), rules(everything))
    }

    @Test
    fun unknownOrNotAvailableSecurityTypeIsNeverGuessed() {
        assertEquals(emptySet<String>(), rules(NetworkSecurityTestData.olderAndroidWifi))
        assertEquals(emptySet<String>(), rules(NetworkSecurityTestData.unknownTypeWifi))
    }

    @Test
    fun everyCombinationStaysInformationalExplainedAndActionable() {
        val snapshots = NetworkSecurityTestData.allSnapshots
        assertEquals(1_440, snapshots.size)
        var findings = 0
        snapshots.forEach { snapshot ->
            NetworkSecurityRules.evaluate(snapshot, at).forEach { finding ->
                findings++
                assertEquals(Classification.INFORMATIONAL, finding.classification)
                assertEquals(EvidenceLevel.CAPABILITY, finding.evidenceLevel)
                assertTrue(finding.explanation.recommendedActions.isNotEmpty())
                assertEquals(listOf(UserAction.WIFI_SETTINGS), finding.explanation.recommendedActions)
                assertEquals(NetworkSecurityRules.CURRENT_WIFI, finding.subject)
                assertEquals(NetworkSecurityRules.all.single { it.id == finding.ruleId }.version, finding.ruleVersion)
            }
        }
        assertTrue("some combinations make findings", findings > 0)
    }

    @Test
    fun onlyOpenAndWepMakeASecurityTypeFinding() {
        NetworkSecurityTestData.allSnapshots.forEach { snapshot ->
            val typeFindings = NetworkSecurityRules.evaluate(snapshot, at)
                .filter { it.evidence.any { item -> item.kind == EvidenceKind.WIFI_SECURITY_TYPE } }
            val type = (snapshot.securityType as? Fact.Known)?.value
            val expected = snapshot.transport == NetworkSecurityTransport.WIFI &&
                (type == WifiSecurity.OPEN || type == WifiSecurity.WEP)
            assertEquals("$snapshot", expected, typeFindings.isNotEmpty())
        }
        // Spelled out for OD-064: PSK (WPA/WPA2) and SAE (WPA3) never make one.
        listOf(WifiSecurity.WPA_PERSONAL, WifiSecurity.WPA3_PERSONAL).forEach { type ->
            val snapshot = NetworkSecurityTestData.homeWifi.copy(securityType = Fact.Known(type))
            assertEquals(emptySet<String>(), rules(snapshot))
        }
    }

    @Test
    fun ruleFiresExactlyForItsCondition() {
        NetworkSecurityTestData.allSnapshots.forEach { snapshot ->
            val onWifi = snapshot.transport == NetworkSecurityTransport.WIFI
            val type = (snapshot.securityType as? Fact.Known)?.value
            val expected = buildSet {
                if (onWifi && type == WifiSecurity.OPEN) add("NS-01")
                if (onWifi && type == WifiSecurity.WEP) add("NS-02")
                if (onWifi && snapshot.captivePortal) add("NS-03")
                if (onWifi && snapshot.proxySet) add("NS-04")
            }
            assertEquals("$snapshot", expected, rules(snapshot))
        }
    }

    @Test
    fun explanationsAreKeysWithWhatThisDoesNotShow() {
        val all = NetworkSecurityTestData.openWifi.copy(captivePortal = true, proxySet = true)
        val wep = NetworkSecurityTestData.wepWifi
        val findings = NetworkSecurityRules.evaluate(all, at) + NetworkSecurityRules.evaluate(wep, at)
        assertEquals(listOf("NS-01", "NS-03", "NS-04", "NS-02"), findings.map { it.ruleId })
        findings.forEach { finding ->
            val key = "netsec_" + finding.ruleId.lowercase().replace("-", "")
            assertEquals("${key}_summary", finding.explanation.summary.key)
            assertEquals(NETSEC_WHY, finding.explanation.whyClassified.key)
            assertEquals("${key}_does_not_prove", finding.explanation.whatThisDoesNotProve?.key)
        }
    }

    @Test
    fun subjectIdentifiesNoNetworkAndIdsAreStable() {
        val subject = NetworkSecurityRules.CURRENT_WIFI
        assertEquals(Subject.Network("wifi:current"), subject)
        val first = finding(NetworkSecurityTestData.openWifi, "NS-01")
        val later = NetworkSecurityRules.evaluate(NetworkSecurityTestData.openWifi, at.plusSeconds(60)).single()
        assertEquals(Finding.stableId("NS-01", subject), first.id)
        assertEquals(first.id, later.id)
    }

    @Test
    fun theModelRefusesAnythingAboveInformationalForOneItem() {
        // A rule cannot reach "Review recommended" with one level-1 item, and Confirmed Threat cannot be built at all.
        val item = finding(NetworkSecurityTestData.openWifi, "NS-01").evidence
        val text = finding(NetworkSecurityTestData.openWifi, "NS-01").explanation
        val suspicious = Finding.create(
            ruleId = "NS-01",
            ruleVersion = 1,
            subject = NetworkSecurityRules.CURRENT_WIFI,
            classification = Classification.SUSPICIOUS,
            evidence = item,
            explanation = text,
            seenAt = at,
        )
        assertEquals(FindingResult.Rejected(FindingViolation.SINGLE_CAPABILITY_ITEM), suspicious)
        val confirmed = Finding.create(
            ruleId = "NS-01",
            ruleVersion = 1,
            subject = NetworkSecurityRules.CURRENT_WIFI,
            classification = Classification.CONFIRMED_THREAT,
            evidence = item,
            explanation = text,
            seenAt = at,
        )
        assertEquals(FindingResult.Rejected(FindingViolation.ABOVE_CEILING), confirmed)
        assertTrue(NetworkSecurityRules.create(NS01, item, text, at) is FindingResult.Created)
    }
}
