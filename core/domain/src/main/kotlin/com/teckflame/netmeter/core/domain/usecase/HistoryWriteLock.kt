package com.teckflame.netmeter.core.domain.usecase

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One change to the stored history at a time (OD-037): the copy at app open ([SyncUsageHistoryUseCase]), a retention
 * change ([SetRetentionUseCase]) and delete all ([DeleteAllDataUseCase]). Without it, a copy that read the settings
 * before delete all could store days from before the new "history starts" cutoff after delete all finished. With
 * it, delete all waits for a running copy (at most seconds, probe P9) and the next copy sees the cutoff.
 */
@Singleton
class HistoryWriteLock @Inject constructor() {
    private val mutex = Mutex()

    /** Whether a change holds the lock now (for tests of the order of a change's steps). */
    internal val isLocked: Boolean get() = mutex.isLocked

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }
}
