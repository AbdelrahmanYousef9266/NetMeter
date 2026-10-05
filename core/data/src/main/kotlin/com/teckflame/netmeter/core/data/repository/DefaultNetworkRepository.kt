package com.teckflame.netmeter.core.data.repository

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * [NetworkRepository] over the Android data sources. Registration with Android runs on the injected I/O dispatcher,
 * so it never blocks the main thread (NFR-PERF-006). Nothing is stored or logged (DC-2, NFR-SECURITY-009).
 */
internal class DefaultNetworkRepository @Inject constructor(
    private val connectivityDataSource: ConnectivityDataSource,
    private val wifiDataSource: WifiDataSource,
    private val deviceStateDataSource: DeviceStateDataSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : NetworkRepository {
    override fun defaultNetwork(): Flow<DefaultNetwork?> =
        connectivityDataSource.defaultNetwork().map { it?.let(NetworkMapper::toDomain) }.flowOn(ioDispatcher)

    override fun wifiConnection(): Flow<WifiConnection?> =
        wifiDataSource.wifiConnection().map { it?.let(WifiInfoMapper::toDomain) }.flowOn(ioDispatcher)

    override fun airplaneMode(): Flow<Boolean> = deviceStateDataSource.airplaneMode().flowOn(ioDispatcher)
}
