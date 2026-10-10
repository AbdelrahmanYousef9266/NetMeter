package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.FindingMarkDao
import com.teckflame.netmeter.core.database.FindingMarkEntity
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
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
 * The user's finding marks in Room (schema version 2, OD-046): only "reviewed" and "dismissed", keyed by finding id,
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
    )

    /** A row with an unknown status (never written by this version) is ignored, so it can never hide a finding. */
    private fun FindingMarkEntity.toMark(): FindingMark? = MarkStatus.entries.getOrNull(status)?.let { mark ->
        FindingMark(findingId, mark, signerDigest, evidenceFingerprint, LocalDate.ofEpochDay(markedOn))
    }

    private companion object {
        const val MAX_IDS_PER_DELETE = 500
    }
}
