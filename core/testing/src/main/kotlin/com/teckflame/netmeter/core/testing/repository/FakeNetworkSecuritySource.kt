package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Test double for [NetworkSecuritySource]. Emits nothing until a test sends a snapshot, so tests can observe loading
 * states. [subscribers] lets lifecycle tests check that collection has stopped, the way the real source unregisters
 * its Android callback (TC-V03-011, TC-V06-012).
 */
class FakeNetworkSecuritySource : NetworkSecuritySource {
    private val snapshots = MutableSharedFlow<NetworkSecuritySnapshot>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Number of current collectors. */
    val subscribers: StateFlow<Int> = snapshots.subscriptionCount

    override fun snapshots(): Flow<NetworkSecuritySnapshot> = snapshots

    fun send(snapshot: NetworkSecuritySnapshot) {
        snapshots.tryEmit(snapshot)
    }
}
