package com.teckflame.netmeter.core.detection.networksecurity

import com.teckflame.netmeter.core.detection.DetectionRule
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.Explanation
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.ObservationWindow
import com.teckflame.netmeter.core.domain.model.finding.Subject
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import java.time.Instant

/**
 * One network-security rule (FR-NETSEC-001, -002, -004; V0.6 Plan §4, OD-058). Deterministic; reads only the
 * [NetworkSecuritySnapshot] of the connected Wi-Fi network. Every V0.6 rule uses one level-1 (capability) evidence
 * item, "what the network allows", so the Finding model caps it at Informational ("For your information").
 */
interface NetworkSecurityRule : DetectionRule {

    /** The finding this rule makes about the connected Wi-Fi network, or null if it does not apply. */
    fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): Finding?
}

/**
 * The V0.6 rule set, NS-01..NS-04 (OD-058). Explanations are text keys only; the feature module holds the words.
 * Nothing is stored (OD-059), and the subject identifies no network: [CURRENT_WIFI] is the same for every network.
 */
object NetworkSecurityRules {
    /** "The Wi-Fi network you're connected to now": no SSID, BSSID, or address (OD-057). */
    val CURRENT_WIFI: Subject = Subject.Network("wifi:current")

    val all: List<NetworkSecurityRule> = listOf(NS01, NS02, NS03, NS04)

    /** Every finding for [snapshot]; none unless a Wi-Fi network is connected (Network Security checks Wi-Fi). */
    fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): List<Finding> =
        if (snapshot.transport == NetworkSecurityTransport.WIFI) {
            all.mapNotNull { it.evaluate(snapshot, checkedAt) }
        } else {
            emptyList()
        }

    /** [Finding.create] with [rule]'s id, version, and this rule set's subject; tests use it to check refusals. */
    internal fun create(
        rule: NetworkSecurityRule,
        evidence: List<EvidenceItem>,
        text: Explanation,
        at: Instant,
    ): FindingResult = Finding.create(
        ruleId = rule.id,
        ruleVersion = rule.version,
        subject = CURRENT_WIFI,
        classification = Classification.INFORMATIONAL,
        evidence = evidence,
        explanation = text,
        seenAt = at,
    )
}

/** Why every network finding is shown: a setting Android reports for this Wi-Fi network. */
internal const val NETSEC_WHY = "netsec_why_network_setting"

/** NS-01: the Wi-Fi network is open (no password, no Wi-Fi encryption). Enhanced Open (OWE) is not a finding. */
internal object NS01 : NetworkSecurityRule {
    override val id = "NS-01"

    override val version = 1

    override fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): Finding? =
        securityTypeFinding(this, snapshot, WifiSecurity.OPEN, checkedAt)
}

/** NS-02: the Wi-Fi network uses WEP. */
internal object NS02 : NetworkSecurityRule {
    override val id = "NS-02"

    override val version = 1

    override fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): Finding? =
        securityTypeFinding(this, snapshot, WifiSecurity.WEP, checkedAt)
}

/** NS-03: the Wi-Fi network asks the user to sign in (captive portal). */
internal object NS03 : NetworkSecurityRule {
    override val id = "NS-03"

    override val version = 1

    override fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): Finding? {
        if (!snapshot.captivePortal) return null
        val item = evidence(EvidenceKind.CAPTIVE_PORTAL, EvidenceSource.NETWORK_CAPABILITIES, checkedAt, "captive")
        return networkFinding(this, item, checkedAt)
    }
}

/** NS-04: a proxy is set for the Wi-Fi network. The proxy host is not in the evidence, the text, or the id. */
internal object NS04 : NetworkSecurityRule {
    override val id = "NS-04"

    override val version = 1

    override fun evaluate(snapshot: NetworkSecuritySnapshot, checkedAt: Instant): Finding? {
        if (!snapshot.proxySet) return null
        val item = evidence(EvidenceKind.HTTP_PROXY, EvidenceSource.LINK_PROPERTIES, checkedAt, "proxySet")
        return networkFinding(this, item, checkedAt)
    }
}

/**
 * A security-type finding only when Android reported exactly [type]. UNKNOWN or not available (API 29–30) never
 * makes one: the type is never guessed. PSK (WPA/WPA2), SAE, OWE, and the enterprise types make none (OD-064).
 */
private fun securityTypeFinding(
    rule: NetworkSecurityRule,
    snapshot: NetworkSecuritySnapshot,
    type: WifiSecurity,
    at: Instant,
): Finding? {
    val reported = (snapshot.securityType as? Fact.Known)?.value
    if (reported != type) return null
    val item = EvidenceItem(
        kind = EvidenceKind.WIFI_SECURITY_TYPE,
        level = EvidenceLevel.CAPABILITY,
        source = EvidenceSource.WIFI_INFO,
        window = ObservationWindow.at(at),
        detail = mapOf("securityType" to type.name),
    )
    return networkFinding(rule, item, at)
}

private fun evidence(kind: EvidenceKind, source: EvidenceSource, at: Instant, flag: String) =
    EvidenceItem(kind, EvidenceLevel.CAPABILITY, source, ObservationWindow.at(at), mapOf(flag to "true"))

/**
 * Builds a rule's finding through [Finding.create] only, with keys `netsec_<rule>_summary` and
 * `netsec_<rule>_does_not_prove` and Android's Wi-Fi settings as the action. A rejection means the rule itself is
 * wrong (the rule tests cover every input combination), so it fails loudly instead of hiding a finding.
 */
private fun networkFinding(rule: NetworkSecurityRule, item: EvidenceItem, at: Instant): Finding {
    val key = "netsec_${rule.id.lowercase().replace("-", "")}"
    val text = Explanation(
        summary = TextKey("${key}_summary"),
        whyClassified = TextKey(NETSEC_WHY),
        whatThisDoesNotProve = TextKey("${key}_does_not_prove"),
        recommendedActions = listOf(UserAction.WIFI_SETTINGS),
    )
    return when (val result = NetworkSecurityRules.create(rule, listOf(item), text, at)) {
        is FindingResult.Created -> result.finding
        is FindingResult.Rejected -> error("Rule ${rule.id} broke a Finding invariant: ${result.violation}")
    }
}
