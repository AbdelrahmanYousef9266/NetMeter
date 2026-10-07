package com.teckflame.netmeter.core.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/**
 * Shares one upstream platform registration (a callback or a sampling loop) between all collectors (V0.2 build
 * step 8a, NFR-BATTERY-001). Used by [DefaultNetworkRepository] and [DefaultTrafficRepository].
 *
 * Sharing uses `WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0)`:
 * - the upstream starts when the first collector arrives and stops as soon as the last one leaves; the ViewModels'
 *   own 5 s `WhileSubscribed` window already covers rotation and navigation, so adding a delay here would keep the
 *   platform busy up to 10 s after the screen is hidden (NFR-BATTERY-001 allows 5 s);
 * - a new collector never receives a value from an earlier session, because the replay cache expires at once.
 *
 * **Why it cannot leak.** [scope] lives as long as the process, but the sharing coroutine runs only while there is
 * at least one collector; when the count drops to zero it is cancelled, which closes a `callbackFlow` (unregistering
 * its callback) or ends a sampling loop. Errors are carried as values through the shared flow and rethrown in the
 * collector, so a platform error reaches the ViewModel (which shows the error state) instead of [scope].
 *
 * The upstream runs on [dispatcher], so registration and binder calls never block the main thread (NFR-PERF-006).
 */
internal fun <T> Flow<T>.sharedWhileCollected(scope: CoroutineScope, dispatcher: CoroutineDispatcher): Flow<T> =
    map { Result.success(it) }
        .catch { emit(Result.failure(it)) }
        .flowOn(dispatcher)
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
            replay = 1,
        )
        .map { it.getOrThrow() }
