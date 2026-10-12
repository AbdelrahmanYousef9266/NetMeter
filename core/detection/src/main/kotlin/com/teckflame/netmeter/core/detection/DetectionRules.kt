package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.appsecurity.AppSecurityRules
import com.teckflame.netmeter.core.detection.networksecurity.NetworkSecurityRules
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules

/**
 * The engine's implementations of the domain ports (OD-066): the only entry points `:app` binds and `:core:testing`
 * offers to tests. The rules themselves are unchanged from V0.5 and V0.6 (TC-V07-001).
 */
object DetectionRules {
    val app: AppFindingRules = AppFindingRules(AppSecurityRules::evaluate)

    val network: NetworkFindingRules = NetworkFindingRules(NetworkSecurityRules::evaluate)
}
