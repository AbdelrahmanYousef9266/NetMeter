package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import java.time.Instant

/**
 * The baseline anchors (schema 4, OD-093; Room in `:core:data`). The lifetime rules are in `AnchorRules`; Delete all
 * removes every anchor together with the history ([UsageHistoryRepository.deleteAll]). Nothing calls this before V0.9
 * step 7.
 */
interface BaselineAnchorRepository {
    suspend fun anchors(): List<BaselineAnchor>

    /** Stores [anchor], replacing the app's anchor. */
    suspend fun save(anchor: BaselineAnchor)

    suspend fun remove(packageNames: Collection<String>)
}

/**
 * The digest's first-seen times per app finding id (schema 4, OD-096; Room in `:core:data`). The lifetime rules are in
 * `SeenRules`; Delete all removes every row together with the history ([UsageHistoryRepository.deleteAll]). Nothing
 * calls this before V0.9 step 7.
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

    suspend fun setLastVisit(at: Instant)
}
