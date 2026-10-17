package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.detection.baseline.BaselineRuleSet
import com.teckflame.netmeter.core.detection.correlation.CorrelationRuleSet
import com.teckflame.netmeter.core.detection.networksecurity.NetworkSecurityRules
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAssessment
import com.teckflame.netmeter.core.domain.model.baseline.BaselineHistory
import com.teckflame.netmeter.core.domain.model.baseline.BaselineOutcome
import com.teckflame.netmeter.core.domain.model.baseline.CoveredRange
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.BaselineRules
import com.teckflame.netmeter.core.domain.rules.CorrelationRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import com.teckflame.netmeter.core.domain.rules.RuleOutcome
import java.time.Instant

/**
 * The engine's implementations of the domain ports (OD-066): the only entry points `:app` binds and `:core:testing`
 * offers to tests. Every finding goes through [DetectionEngine] (deduplication, escalation, the V0.7 ceiling), and
 * whatever the engine keeps back is returned to the caller as a rejection (V0.7 step 8), never dropped silently here.
 * The R and NS rules are unchanged from V0.5 and V0.6; `RuleOutputSnapshotTest` checks this route against the
 * committed record (TC-V07-001), `CorrelationOutputSnapshotTest` the C-rules against theirs.
 */
object DetectionRules {
    val app: AppFindingRules = object : AppFindingRules {
        override val ruleIds: Set<String> = AppSecurityRules.all.map { it.id }.toSet()

        override fun check(app: InstalledApp, source: InstallSource, at: Instant): RuleOutcome =
            outcome(AppSecurityRules.evaluate(app, source, at))
    }

    val network: NetworkFindingRules = NetworkFindingRules { snapshot, at ->
        outcome(NetworkSecurityRules.evaluate(snapshot, at))
    }

    val correlation: CorrelationRules = object : CorrelationRules {
        override val ruleIds: Set<String> = CorrelationRuleSet.ownFindingRuleIds

        override fun evaluate(apps: List<AppFindings>, history: BackgroundHistory, at: Instant): CorrelationOutcome =
            CorrelationRuleSet.evaluate(apps, history, at)
    }

    /** V0.9 step 7: B-01 in two phases (the statistic concurrently with the scan, then scope and suppression). */
    val baseline: BaselineRules = object : BaselineRules {
        override val ruleIds: Set<String> = BaselineRuleSet.all.map { it.id }.toSet()

        override fun assess(
            history: BaselineHistory,
            covered: CoveredRange,
            anchors: Map<String, Long>,
        ): BaselineAssessment = BaselineRuleSet.assess(history, covered, anchors)

        override fun evaluate(apps: List<AppFindings>, assessment: BaselineAssessment, at: Instant): BaselineOutcome =
            BaselineRuleSet.finish(apps, assessment, at)
    }

    private fun outcome(findings: List<Finding>): RuleOutcome {
        val result = DetectionEngine.finish(findings)
        return RuleOutcome(result.findings, result.rejected.map { it.toRuleRejection() })
    }
}
