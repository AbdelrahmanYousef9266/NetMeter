package com.teckflame.netmeter.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction

/*
 * Schema version 4 (V0.9, OD-093, OD-096; V0.9 Plan §6, fix 2): the behavioural baseline's anchors and the digest's
 * first-seen times. DC-3, in the same protected file as the history and the marks (excluded from backup and device
 * transfer, PRIV-CTRL-003); Delete all removes both tables (FR-APP-005, PRIV-CTRL-005). No byte value, label, or free
 * text.
 */

/**
 * Where an app's baseline starts (FR-BASELINE-004, OD-093): one row per app.
 *
 * @property appKey the history's key, `pkg:<package name>` (the same format as `app_daily_usage.app_key`).
 * @property anchorDay the first day the baseline may use, as `LocalDate.toEpochDay()`.
 * @property signerDigest the SHA-256 digests of the app's signing certificates when the anchor was written (they
 *   identify the publisher), as marks store them; **null when unknown** (Android didn't give them). The anchor moves
 *   for a signer change only when both the stored and the new signer are known (the V0.7 step 11e rule).
 * @property reason `first`, `reset`, or `signer` (OD-093).
 */
@Entity(tableName = BaselineAnchorEntity.TABLE)
data class BaselineAnchorEntity(
    @PrimaryKey @ColumnInfo(name = "app_key") val appKey: String,
    @ColumnInfo(name = "anchor_day") val anchorDay: Long,
    @ColumnInfo(name = "signer_digest") val signerDigest: String?,
    val reason: String,
) {
    companion object {
        const val TABLE = "baseline_anchor"
    }
}

/**
 * When an app finding was first shown (OD-096, "New since your last visit"): one row per finding id, app findings
 * only (network findings are never stored, OD-059).
 *
 * @property findingId the finding's stable id, SHA-256 of the rule id and the subject (`Finding.stableId`, the
 *   engine's deduplication identity and the marks' key): pseudonymous, not anonymous (see [FindingMarkEntity]).
 * @property firstSeen the time of the scan that first showed it, in epoch milliseconds.
 */
@Entity(tableName = SeenFindingEntity.TABLE)
data class SeenFindingEntity(
    @PrimaryKey @ColumnInfo(name = "finding_id") val findingId: String,
    @ColumnInfo(name = "first_seen_epoch_millis") val firstSeen: Long,
    // NEGATIVE TEST (V0.9 step 10, TC-V09-014 case 05, must fail; never merge): a new column, schema 5 not committed.
    val note: String? = null,
) {
    companion object {
        const val TABLE = "seen_finding"
    }
}

/** Anchors and first-seen times (schema 4). Every function suspends; the database runs them on its query context. */
@Dao
abstract class BaselineStateDao {
    @Query("SELECT * FROM baseline_anchor ORDER BY app_key")
    abstract suspend fun anchors(): List<BaselineAnchorEntity>

    /** Stores [anchors] in one transaction, each replacing its app's anchor (first sight, reset, signer change). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveAnchors(anchors: List<BaselineAnchorEntity>)

    @Query("DELETE FROM baseline_anchor WHERE app_key IN (:appKeys)")
    abstract suspend fun removeAnchors(appKeys: List<String>): Int

    @Query("SELECT * FROM seen_finding ORDER BY finding_id")
    abstract suspend fun seen(): List<SeenFindingEntity>

    /** Adds first-seen times; a finding already stored keeps its time (IGNORE: the first time never moves). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun addSeen(rows: List<SeenFindingEntity>)

    @Query("DELETE FROM seen_finding WHERE finding_id IN (:findingIds)")
    abstract suspend fun removeSeen(findingIds: List<String>): Int

    /** Delete all (FR-APP-005): both tables in one transaction. */
    @Transaction
    open suspend fun deleteAll() {
        deleteAllAnchors()
        deleteAllSeen()
    }

    @Query("DELETE FROM baseline_anchor")
    protected abstract suspend fun deleteAllAnchors(): Int

    @Query("DELETE FROM seen_finding")
    protected abstract suspend fun deleteAllSeen(): Int
}
