package com.teckflame.netmeter.core.detection

/**
 * What every detection rule declares (FR-DETECT-004, OD-067): a unique [id] (registry, `RuleRegistry`) and its own
 * [version], which goes into every finding it makes and so into each mark's evidence fingerprint. A rule's version
 * changes only when its logic changes; each rule's rationale and known false positives are in the rule catalogue
 * (`docs/03-architecture/detection-rules.md`, checked by `RuleCatalogueTest`).
 */
interface DetectionRule {
    val id: String

    val version: Int
}
