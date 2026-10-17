package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.detection.baseline.BaselineRuleSet
import com.teckflame.netmeter.core.detection.correlation.CorrelationRuleSet
import com.teckflame.netmeter.core.detection.networksecurity.NetworkSecurityRules

/**
 * Every rule the engine evaluates (FR-DETECT-004, OD-067). Rule ids are unique: [of] refuses a list with a repeated
 * id, so a second rule can never take over another rule's findings or marks. The rule catalogue
 * (`docs/03-architecture/detection-rules.md`) has one section per registered rule, with the same id and version
 * (`RuleCatalogueTest`, both directions).
 */
object RuleRegistry {
    val all: List<DetectionRule> =
        of(AppSecurityRules.all + NetworkSecurityRules.all + CorrelationRuleSet.all + BaselineRuleSet.all)

    /** [rules] unchanged, or an [IllegalArgumentException] naming every repeated id. */
    fun of(rules: List<DetectionRule>): List<DetectionRule> {
        val repeated = rules.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(repeated.isEmpty()) { "Repeated rule ids: ${repeated.sorted()}" }
        return rules
    }
}
