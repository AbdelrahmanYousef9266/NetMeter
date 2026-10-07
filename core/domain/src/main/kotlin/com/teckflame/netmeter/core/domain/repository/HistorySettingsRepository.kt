package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import kotlinx.coroutines.flow.Flow

/** History settings (DataStore, FR-APP-004). Implemented in `:core:data`. */
interface HistorySettingsRepository {
    /** The current settings, and every change. */
    fun settings(): Flow<HistorySettings>

    /** The current settings, once. */
    suspend fun current(): HistorySettings

    /** Replaces the settings with [transform] applied to the current ones, atomically. */
    suspend fun update(transform: (HistorySettings) -> HistorySettings)
}
