package com.teckflame.netmeter.core.data.history

import com.teckflame.netmeter.core.data.di.ApplicationScope
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.time.Clock
import com.teckflame.netmeter.core.domain.usecase.HistorySyncResult
import com.teckflame.netmeter.core.domain.usecase.SyncUsageHistoryUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One finished copy: its [result] (null after an unexpected failure), how long it took including the purge
 * ([durationMillis], elapsed real time), and its [number] since the process started. Counts and times only.
 */
data class HistorySyncRun(val result: HistorySyncResult?, val durationMillis: Long, val number: Int)

/**
 * Runs the history copy and purge when NetMeter is opened (OD-033, OD-034), and only then: never on a schedule and
 * never while NetMeter is in the background (NFR-BATTERY-001, TC-V03-011).
 *
 * MainActivity calls [onStarted] from `onStart` and [onStopped] from `onStop`. A foreground is the time between an
 * `onStart` and an `onStop` that is not a configuration change, so a rotation does not count as a new open:
 * - at most one copy per foreground;
 * - one copy at a time: a copy that is still running when NetMeter is opened again makes the new open skip (the
 *   running copy finishes the same work; the copy is idempotent);
 * - the copy runs in the application scope on the I/O dispatcher and finishes within seconds (probe P9: 90 days in
 *   about 1 s); if NetMeter is closed meanwhile it still finishes, and nothing is scheduled afterwards.
 *
 * Not `ProcessLifecycleOwner`, so this adds nothing to the manifest. Errors never escape: an unexpected failure is
 * reported in [lastResult] as null and the next open tries again. Nothing is logged (OD-038).
 */
@Singleton
class HistorySyncOnOpen @Inject internal constructor(
    private val sync: SyncUsageHistoryUseCase,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) {
    private val running = Mutex()
    private var inForeground = false
    private val result = MutableStateFlow<HistorySyncResult?>(null)
    private val run = MutableStateFlow<HistorySyncRun?>(null)
    private var runs = 0

    /** The result of the last copy, or null before the first one (or after an unexpected failure). */
    val lastResult: StateFlow<HistorySyncResult?> = result.asStateFlow()

    /** The last finished copy with its duration, or null before the first one (debug timing, TC-V04-013). */
    val lastRun: StateFlow<HistorySyncRun?> = run.asStateFlow()

    /** Call on the main thread from `Activity.onStart`. */
    fun onStarted() {
        if (inForeground) return
        inForeground = true
        scope.launch(ioDispatcher) {
            if (!running.tryLock()) return@launch
            try {
                val started = clock.elapsedRealtimeMillis()
                val finished = runSync()
                result.value = finished
                run.value = HistorySyncRun(finished, clock.elapsedRealtimeMillis() - started, ++runs)
            } finally {
                running.unlock()
            }
        }
    }

    /** Call on the main thread from `Activity.onStop`, with `isChangingConfigurations`. */
    fun onStopped(changingConfigurations: Boolean) {
        if (!changingConfigurations) inForeground = false
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun runSync(): HistorySyncResult? = try {
        sync()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        null
    }
}
