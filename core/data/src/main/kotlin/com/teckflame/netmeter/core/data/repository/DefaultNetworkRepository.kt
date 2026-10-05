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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [NetworkRepository] over the Android data sources. Nothing is stored or logged (DC-2, NFR-SECURITY-009).
 *
 * **One registration for all collectors.** Each flow is shared in [applicationScope], so the dashboard card and
 * the Network screen use a single pair of Android callbacks instead of one pair each. Sharing uses
 * `WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0)`:
 * - the callbacks are registered when the first collector arrives and unregistered as soon as the last one leaves;
 *   the ViewModels' own 5 s `WhileSubscribed` window already covers rotation and navigation, so adding a delay
 *   here would keep callbacks up to 10 s after the screen is hidden (NFR-BATTERY-001 allows 5 s);
 * - a new collector never receives a value from an earlier session, because the replay cache expires at once.
 *
 * **Why it cannot leak.** [applicationScope] lives as long as the process, but the sharing coroutine runs only
 * while there is at least one collector; when the count drops to zero it is cancelled, which closes each
 * `callbackFlow` and unregisters its callback. The data sources hold only the application context. Errors are
 * carried as values through the shared flow and rethrown in the collector, so a platform error reaches the
 * ViewModel (which shows the error state) instead of the application scope.
 *
 * Registration with Android runs on the injected I/O dispatcher, so it never blocks the main thread (NFR-PERF-006).
 */
@Singleton
internal class DefaultNetworkRepository @Inject constructor(
    connectivityDataSource: ConnectivityDataSource,
    wifiDataSource: WifiDataSource,
    deviceStateDataSource: DeviceStateDataSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) : NetworkRepository {
    private val defaultNetwork: Flow<DefaultNetwork?> =
        connectivityDataSource.defaultNetwork().map { it?.let(NetworkMapper::toDomain) }.sharedWhileCollected()

    private val wifiConnection: Flow<WifiConnection?> =
        wifiDataSource.wifiConnection().map { it?.let(WifiInfoMapper::toDomain) }.sharedWhileCollected()

    private val airplaneMode: Flow<Boolean> = deviceStateDataSource.airplaneMode().sharedWhileCollected()

    override fun defaultNetwork(): Flow<DefaultNetwork?> = defaultNetwork

    override fun wifiConnection(): Flow<WifiConnection?> = wifiConnection

    override fun airplaneMode(): Flow<Boolean> = airplaneMode

    private fun <T> Flow<T>.sharedWhileCollected(): Flow<T> = map { Result.success(it) }
        .catch { emit(Result.failure(it)) }
        .flowOn(ioDispatcher)
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
            replay = 1,
        )
        .map { it.getOrThrow() }
}
