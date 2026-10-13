package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.FindingMarkDao
import com.teckflame.netmeter.core.database.FindingMarkEntity
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/**
 * Truncates the database's write-ahead log to 0 bytes (`NetMeterDatabase.truncateWal`, PRIV-CTRL-005). A seam, so
 * the repository's JVM tests need no database; false means a reader kept the checkpoint blocked.
 */
internal fun interface WalTruncation {
    suspend fun truncate(): Boolean
}

/**
 * The user's finding marks in Room (schema version 2, OD-046; schema 3 adds the marked classification and evidence
 * kinds, OD-071): only "reviewed" and "dismissed", keyed by finding id,
 * with the signer digest and evidence fingerprint the domain checks before a mark applies. Stale marks (an app
 * removed, a rule no longer triggering, signer or evidence changed) are removed by the scan use case; Delete all
 * removes every mark before the history is deleted and the files are erased (FR-APP-005, PRIV-CTRL-005).
 * "Reset reviewed findings" ([removeAll]) truncates the write-ahead log after the delete, so the deleted rows do
 * not linger in it (`secure_delete` already zeroes them in the database file); no `VACUUM` (V0.5 step 9b).
 * Nothing is logged.
 */
internal class DefaultFindingMarkRepository @Inject constructor(
    private val dao: FindingMarkDao,
    private val walTruncation: WalTruncation,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : FindingMarkRepository {
    override suspend fun marks(): List<FindingMark> = withContext(ioDispatcher) { dao.all().mapNotNull { it.toMark() } }

    override suspend fun save(mark: FindingMark) = withContext(ioDispatcher) { dao.save(mark.toEntity()) }

    override suspend fun remove(findingIds: Collection<String>) = withContext(ioDispatcher) {
        // SQLite limits the number of bound parameters; chunks keep any number of stale marks safe.
        findingIds.distinct().chunked(MAX_IDS_PER_DELETE).forEach { dao.remove(it) }
    }

    /**
     * Deletes every mark, then truncates the WAL. If a reader keeps the checkpoint blocked (after retries), the rows
     * are deleted all the same and the next truncation (purge, delete all, the next reset) clears the log.
     */
    override suspend fun removeAll() = withContext(ioDispatcher) {
        dao.deleteAll()
        walTruncation.truncate()
        Unit
    }

    private fun FindingMark.toEntity() = FindingMarkEntity(
        findingId = findingId,
        status = status.ordinal,
        signerDigest = signerDigest,
        evidenceFingerprint = evidenceFingerprint,
        markedOn = markedOn.toEpochDay(),
        classification = classification?.name,
        evidenceKinds = evidenceKinds?.map { it.name }?.sorted()?.joinToString(KIND_SEPARATOR),
    )

    /**
     * A row with an unknown status (never written by this version) is ignored, so it can never hide a finding.
     * Schema 3 (V0.7): a null classification or evidence-kind list is a mark set before V0.7 (unknown); so is a value
     * this version does not know (never written by it): only "what changed since you marked it" is then omitted.
     */
    private fun FindingMarkEntity.toMark(): FindingMark? = MarkStatus.entries.getOrNull(status)?.let { mark ->
        FindingMark(
            findingId = findingId,
            status = mark,
            signerDigest = signerDigest,
            evidenceFingerprint = evidenceFingerprint,
            markedOn = LocalDate.ofEpochDay(markedOn),
            classification = classification?.let { name -> Classification.entries.firstOrNull { it.name == name } },
            evidenceKinds = evidenceKinds?.let(::kinds),
        )
    }

    /** `"A,B"` to its kinds; `""` is no kind; null if any name is unknown. */
    private fun kinds(stored: String): Set<EvidenceKind>? {
        val names = stored.split(KIND_SEPARATOR).filter { it.isNotEmpty() }
        val kinds = names.mapNotNull { name -> EvidenceKind.entries.firstOrNull { it.name == name } }
        return kinds.toSet().takeIf { kinds.size == names.size }
    }

    private companion object {
        const val MAX_IDS_PER_DELETE = 500
        const val KIND_SEPARATOR = ","
    }
}
