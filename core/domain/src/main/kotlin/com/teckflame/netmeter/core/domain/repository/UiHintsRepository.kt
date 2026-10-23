package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.ui.UiHints
import kotlinx.coroutines.flow.Flow

/**
 * The UI-only values of V0.96 (UX-06's "What NetLucid checks" cards, UX-07's privacy card), kept with the settings so
 * Delete all data resets them.
 */
interface UiHintsRepository {
    /** The current values, and every change. */
    fun hints(): Flow<UiHints>

    /** Replaces the values with [transform] applied to the current ones, atomically. */
    suspend fun update(transform: (UiHints) -> UiHints)
}
