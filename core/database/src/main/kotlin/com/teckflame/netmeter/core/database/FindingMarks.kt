package com.teckflame.netmeter.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query

/**
 * Schema version 2 (V0.5, OD-046, ADR-0015): the user's "reviewed" / "dismissed" marks on app-security findings, the
 * only app-security data NetMeter stores. DC-3 (a mark shows that some app had a finding), so the table lives in the
 * same protected file as the history and Delete all removes it (FR-APP-005, PRIV-CTRL-005). No package name, label,
 * or free text: the finding id is already a SHA-256 of the rule id and the app (`Finding.stableId`).
 *
 * @property findingId the finding's stable id (64 hex characters).
 * @property status 0 reviewed, 1 dismissed (the only two marks, OD-046).
 * @property signerDigest the app's signing-certificate digests when marked; a different signer resets the mark.
 * @property evidenceFingerprint SHA-256 of the evidence when marked; different evidence resets the mark.
 * @property markedOn the local day of the mark, as `LocalDate.toEpochDay()`.
 */
@Entity(tableName = FindingMarkEntity.TABLE)
data class FindingMarkEntity(
    @PrimaryKey @ColumnInfo(name = "finding_id") val findingId: String,
    val status: Int,
    @ColumnInfo(name = "signer_digest") val signerDigest: String,
    @ColumnInfo(name = "evidence_fingerprint") val evidenceFingerprint: String,
    @ColumnInfo(name = "marked_on") val markedOn: Long,
) {
    companion object {
        const val TABLE = "finding_acknowledgement"
    }
}

/** The finding marks (OD-046). Every function suspends; the database runs them on its query context. */
@Dao
interface FindingMarkDao {
    @Query("SELECT * FROM finding_acknowledgement ORDER BY finding_id")
    suspend fun all(): List<FindingMarkEntity>

    /** Stores [mark], replacing any mark for the same finding. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(mark: FindingMarkEntity)

    /** Removes the marks of these findings (undo, stale marks after a scan); returns the rows deleted. */
    @Query("DELETE FROM finding_acknowledgement WHERE finding_id IN (:findingIds)")
    suspend fun remove(findingIds: List<String>): Int

    /** "Reset reviewed findings" and Delete all; returns the rows deleted. */
    @Query("DELETE FROM finding_acknowledgement")
    suspend fun deleteAll(): Int

    @Query("SELECT COUNT(*) FROM finding_acknowledgement")
    suspend fun count(): Int
}
