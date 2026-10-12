package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Network Security for its screen and the dashboard card (FR-NETSEC-001, -002, -004; V0.6 Plan §4, §6).
 *
 * Logic (ADR-0002 amendment): evaluates rules NS-01..NS-04 on each new snapshot of the connected Wi-Fi network, only
 * when the snapshot changed. Runs on demand only: a cold flow that reads Android while the screen collects it and
 * stops with the collection. Nothing is scheduled, cached, or stored (OD-059).
 */
class ObserveNetworkSecurityUseCase @Inject constructor(
    private val source: NetworkSecuritySource,
    private val clock: Clock,
    private val rules: NetworkFindingRules,
) {
    operator fun invoke(): Flow<NetworkSecurityCheck> = source.snapshots()
        .distinctUntilChanged()
        .map { snapshot -> NetworkSecurityCheck(snapshot, rules.evaluate(snapshot, clock.now())) }
}
