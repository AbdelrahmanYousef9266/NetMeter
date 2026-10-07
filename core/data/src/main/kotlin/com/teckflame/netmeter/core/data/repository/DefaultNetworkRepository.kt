package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.di.ApplicationScope
import com.teckflame.netmeter.core.data.source.network.ConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.DeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.NetworkMapper
import com.teckflame.netmeter.core.data.source.network.WifiDataSource
import com.teckflame.netmeter.core.data.source.network.WifiInfoMapper
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import com.teckflame.netmeter.core.domain.repository.NetworkRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [NetworkRepository] over the Android data sources. Nothing is stored or logged (DC-2, NFR-SECURITY-009).
 *
 * **One registration for all collectors.** Each flow is shared in [applicationScope] with [sharedWhileCollected],
 * so the dashboard card and the Network screen use a single pair of Android callbacks instead of one pair each.
 * The callbacks are registered when the first collector arrives and unregistered as soon as the last one leaves;
 * see [sharedWhileCollected] for the timing, the no-leak argument, and error handling.
 */
@Singleton
internal class DefaultNetworkRepository @Inject constructor(
    connectivityDataSource: ConnectivityDataSource,
    wifiDataSource: WifiDataSource,
    deviceStateDataSource: DeviceStateDataSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) : NetworkRepository {
    private val defaultNetwork: Flow<DefaultNetwork?> = connectivityDataSource.defaultNetwork()
        .map { it?.let(NetworkMapper::toDomain) }
        .sharedWhileCollected(applicationScope, ioDispatcher)

    private val wifiConnection: Flow<WifiConnection?> = wifiDataSource.wifiConnection()
        .map { it?.let(WifiInfoMapper::toDomain) }
        .sharedWhileCollected(applicationScope, ioDispatcher)

    private val airplaneMode: Flow<Boolean> =
        deviceStateDataSource.airplaneMode().sharedWhileCollected(applicationScope, ioDispatcher)

    override fun defaultNetwork(): Flow<DefaultNetwork?> = defaultNetwork

    override fun wifiConnection(): Flow<WifiConnection?> = wifiConnection

    override fun airplaneMode(): Flow<Boolean> = airplaneMode
}
