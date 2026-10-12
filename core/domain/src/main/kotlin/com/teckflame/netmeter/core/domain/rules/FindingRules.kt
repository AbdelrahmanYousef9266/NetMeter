package com.teckflame.netmeter.core.domain.rules

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import java.time.Instant

/*
 * Ports to the detection engine (V0.7 Plan §1, OD-066, ADR-0017). The rules live in `:core:detection`, which depends
 * on this module; `:core:domain` depends on nothing, so its use cases reach the rules only through these interfaces.
 * `:app` binds them to the engine; tests get the real rules through `:core:testing` (`TestFindingRules`).
 */

/** The app rules (R-01..R-09): every finding about [app], installed from [source], checked at [at]. */
fun interface AppFindingRules {
    fun evaluate(app: InstalledApp, source: InstallSource, at: Instant): List<Finding>
}

/** The network rules (NS-01..NS-04): every finding about the connected Wi-Fi network in [snapshot]. */
fun interface NetworkFindingRules {
    fun evaluate(snapshot: NetworkSecuritySnapshot, at: Instant): List<Finding>
}
