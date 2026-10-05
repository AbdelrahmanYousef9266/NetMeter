package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.domain.repository.NetworkRepository
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

/**
 * Test double for [NetworkRepository]. Each flow emits nothing until a test sends a value, so tests can observe
 * loading states. [defaultNetworkSubscribers] lets lifecycle tests check that collection has stopped, the way the
 * real repository unregisters its Android callbacks.
 */
class FakeNetworkRepository : NetworkRepository {
    private val defaultNetwork = replayingFlow<DefaultNetwork?>()
    private val wifiConnection = replayingFlow<WifiConnection?>()
    private val airplaneMode = replayingFlow<Boolean>()

    /** Number of current collectors of [defaultNetwork]. */
    val defaultNetworkSubscribers: StateFlow<Int> = defaultNetwork.subscriptionCount

    /** When set, the next collection of [defaultNetwork] fails with it, the way a platform error would. */
    var defaultNetworkFailure: Throwable? = null

    override fun defaultNetwork(): Flow<DefaultNetwork?> =
        defaultNetworkFailure?.let { failure -> flow { throw failure } } ?: defaultNetwork

    override fun wifiConnection(): Flow<WifiConnection?> = wifiConnection

    override fun airplaneMode(): Flow<Boolean> = airplaneMode

    fun sendDefaultNetwork(network: DefaultNetwork?) {
        defaultNetwork.tryEmit(network)
    }

    fun sendWifiConnection(wifi: WifiConnection?) {
        wifiConnection.tryEmit(wifi)
    }

    fun sendAirplaneMode(on: Boolean) {
        airplaneMode.tryEmit(on)
    }

    /** Sends a complete state in one call. */
    fun send(network: DefaultNetwork?, wifi: WifiConnection? = null, airplaneModeOn: Boolean = false) {
        sendDefaultNetwork(network)
        sendWifiConnection(wifi)
        sendAirplaneMode(airplaneModeOn)
    }

    private fun <T> replayingFlow() = MutableSharedFlow<T>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
}
