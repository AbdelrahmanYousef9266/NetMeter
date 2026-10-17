package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * The baseline anchors (schema 4, OD-093; Room in `:core:data`). The lifetime rules are in `AnchorRules`; Delete all
 * removes every anchor together with the history ([UsageHistoryRepository.deleteAll]). The app scan reads and writes
 * it since V0.9 step 7 (`BaselineScan`).
 */
interface BaselineAnchorRepository {
    suspend fun anchors(): List<BaselineAnchor>

    /** Stores [anchors] in one write, each replacing its app's anchor (V0.9 step 7: a first scan writes many). */
    suspend fun save(anchors: Collection<BaselineAnchor>)

    suspend fun remove(packageNames: Collection<String>)
}

/**
 * The digest's first-seen times per app finding id (schema 4, OD-096; Room in `:core:data`). The lifetime rules are in
 * `SeenRules`; Delete all removes every row together with the history ([UsageHistoryRepository.deleteAll]). The app
 * scan reads and writes it since V0.9 step 7 (`BaselineScan`).
 */
interface SeenFindingRepository {
    suspend fun firstSeen(): Map<String, Instant>

    /** Adds first-seen times; a finding id already stored keeps its time. */
    suspend fun add(firstSeen: Map<String, Instant>)

    suspend fun remove(findingIds: Collection<String>)
}

/**
 * When the Security Alerts list was last shown after a completed scan (OD-096; `alerts_last_visit_epoch_millis` in the
 * settings DataStore). Delete all clears it in the same write as the history-start cutoff. Nothing calls this before
 * V0.9 step 8.
 */
interface AlertsVisitRepository {
    /** The last visit, or null when never visited (or since Delete all). */
    suspend fun lastVisit(): Instant?

    /** [lastVisit] and every change (the dashboard's "New since your last visit", V0.9 step 8). */
    fun lastVisits(): Flow<Instant?>

    suspend fun setLastVisit(at: Instant)
}
