package com.teckflame.netmeter.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query

/**
 * Schema version 2 (V0.5, OD-046, ADR-0015), two columns added in version 3 (V0.7, OD-071): the user's "reviewed" /
 * "dismissed" marks on app-security findings, the only app-security data NetMeter stores. DC-3, so the table lives in
 * the same protected file as the history and Delete all removes it (FR-APP-005, PRIV-CTRL-005). No label or free
 * text.
 *
 * The finding id is SHA-256 of the rule id and the app's package name (`Finding.stableId`): **pseudonymous, not
 * anonymous**. Package names can be listed, so anyone who can read this table can recompute the id for each package
 * and tell which app a mark belongs to. The signer digest identifies the app publisher's signing certificate.
 *
 * @property findingId the finding's stable id (64 hex characters; see above).
 * @property status 0 reviewed, 1 dismissed (the only two marks, OD-046).
 * @property signerDigest the SHA-256 digests of the app's signing certificates when marked (they identify the
 *   publisher); a different signer resets the mark.
 * @property evidenceFingerprint SHA-256 of the evidence when marked; different evidence resets the mark.
 * @property markedOn the local day of the mark, as `LocalDate.toEpochDay()`.
 * @property classification schema 3 (V0.7, OD-071): the classification the user marked, as its enum name
 *   (`INFORMATIONAL`, `SUSPICIOUS`); **null = marked before V0.7** (the 2 → 3 migration leaves it null: unknown).
 * @property evidenceKinds schema 3 (V0.7, OD-071): the kinds of the finding's evidence when marked, as sorted, distinct
 *   enum names joined by a comma (kinds only, never values); **null = marked before V0.7** (unknown).
 */
@Entity(tableName = FindingMarkEntity.TABLE)
data class FindingMarkEntity(
    @PrimaryKey @ColumnInfo(name = "finding_id") val findingId: String,
    val status: Int,
    @ColumnInfo(name = "signer_digest") val signerDigest: String,
    @ColumnInfo(name = "evidence_fingerprint") val evidenceFingerprint: String,
    @ColumnInfo(name = "marked_on") val markedOn: Long,
    @ColumnInfo(name = "classification") val classification: String? = null,
    @ColumnInfo(name = "evidence_kinds") val evidenceKinds: String? = null,
    @ColumnInfo(name = "note") val note: String? = null,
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
