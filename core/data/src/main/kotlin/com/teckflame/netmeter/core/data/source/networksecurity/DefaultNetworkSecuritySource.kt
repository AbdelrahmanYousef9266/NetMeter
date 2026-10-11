package com.teckflame.netmeter.core.data.source.networksecurity

import com.teckflame.netmeter.core.data.di.ApplicationScope
import com.teckflame.netmeter.core.data.repository.sharedWhileCollected
import com.teckflame.netmeter.core.data.source.network.SilentSourceGuard
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [NetworkSecuritySource] over the two network callbacks (FR-NETSEC-001, -002; V0.6 Plan §3, §6, step 6).
 *
 * A cold `callbackFlow`: the callbacks are registered when the first collector arrives and unregistered in
 * `awaitClose` when the last one leaves. Shared like V0.2's network flows ([sharedWhileCollected]), so the screen and
 * the dashboard card use one pair of callbacks; it runs on the I/O dispatcher. No worker, alarm, receiver, or
 * service; nothing is stored or logged (OD-059, NFR-BATTERY-001).
 */
@Singleton
internal class DefaultNetworkSecuritySource @Inject constructor(
    private val platform: NetworkSecurityPlatform,
    @param:IoDispatcher ioDispatcher: CoroutineDispatcher,
    @param:ApplicationScope applicationScope: CoroutineScope,
) : NetworkSecuritySource {
    private val snapshots: Flow<NetworkSecuritySnapshot> = callbackFlow {
        val guard = SilentSourceGuard<NetworkSecuritySnapshot> { trySend(it) }
        val tracker = NetworkSecurityTracker(platform::defaultProxySet, guard::send)
        // The default-network callback is silent while there is no network, so say "no network" up front.
        if (!platform.hasDefaultNetwork()) tracker.noDefaultNetwork()
        val unregister = platform.register(tracker)
        // A network torn down while Android processes the registration would leave the source silent (RISK-032).
        launch { guard.settle(none = NO_NETWORK) { !platform.hasDefaultNetwork() } }
        awaitClose { unregister() }
    }.distinctUntilChanged().sharedWhileCollected(applicationScope, ioDispatcher)

    override fun snapshots(): Flow<NetworkSecuritySnapshot> = snapshots

    private companion object {
        val NO_NETWORK = NetworkSecuritySnapshot.withoutWifi(NetworkSecurityTransport.NONE)
    }
}
