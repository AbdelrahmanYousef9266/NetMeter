package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.detection.networksecurity.NetworkSecurityRules
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules

/**
 * The engine's implementations of the domain ports (OD-066): the only entry points `:app` binds and `:core:testing`
 * offers to tests. Every finding goes through [DetectionEngine.finish] (deduplication and the V0.7 ceiling); the
 * rules themselves are unchanged from V0.5 and V0.6, and `RuleOutputSnapshotTest` checks this route against the
 * committed record (TC-V07-001).
 */
object DetectionRules {
    val app: AppFindingRules = AppFindingRules { app, source, at ->
        DetectionEngine.finish(AppSecurityRules.evaluate(app, source, at)).findings
    }

    val network: NetworkFindingRules = NetworkFindingRules { snapshot, at ->
        DetectionEngine.finish(NetworkSecurityRules.evaluate(snapshot, at)).findings
    }
}
