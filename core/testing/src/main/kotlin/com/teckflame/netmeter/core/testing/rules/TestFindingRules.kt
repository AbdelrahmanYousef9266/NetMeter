package com.teckflame.netmeter.core.testing.rules

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.correlation.AppFindings
import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationOutcome
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.CorrelationRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
import com.teckflame.netmeter.core.domain.rules.RuleOutcome
import java.time.Instant

/**
 * The real detection rules for tests, typed only as the domain ports (V0.7 step 6, option A). `:core:testing` depends
 * on `:core:detection` with `implementation`, so no test module can import a `:core:detection` class.
 *
 * Every test that goes through these ports asserts that the engine kept nothing back (V0.7 step 8): a rejection fails
 * the test at once ([RejectionPolicy.FailFast]), also where the caller only reads the findings.
 */
object TestFindingRules {
    val app: AppFindingRules = object : AppFindingRules {
        override val ruleIds: Set<String> = DetectionRules.app.ruleIds

        override fun check(app: InstalledApp, source: InstallSource, at: Instant): RuleOutcome =
            DetectionRules.app.check(app, source, at).also { RejectionPolicy.FailFast.onRejected(it.rejected) }
    }

    val network: NetworkFindingRules = NetworkFindingRules { snapshot, at ->
        DetectionRules.network.check(snapshot, at).also { RejectionPolicy.FailFast.onRejected(it.rejected) }
    }

    val correlation: CorrelationRules = object : CorrelationRules {
        override val ruleIds: Set<String> = DetectionRules.correlation.ruleIds

        override fun evaluate(apps: List<AppFindings>, history: BackgroundHistory, at: Instant): CorrelationOutcome =
            DetectionRules.correlation.evaluate(apps, history, at).also {
                RejectionPolicy.FailFast.onRejected(it.rejected)
            }
    }
}
