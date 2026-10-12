package com.teckflame.netmeter.core.testing.rules

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules

/**
 * The real detection rules for tests, typed only as the domain ports (V0.7 step 6, option A). `:core:testing` depends
 * on `:core:detection` with `implementation`, so no test module can import a `:core:detection` class.
 */
object TestFindingRules {
    val app: AppFindingRules = DetectionRules.app

    val network: NetworkFindingRules = DetectionRules.network
}
