package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.FindingMarkDao
import com.teckflame.netmeter.core.database.FindingMarkEntity
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * TC-V05-009 (JVM part; OD-046): the marks repository maps statuses and days both ways, never lets an unknown status
 * hide a finding, and removes any number of ids in chunks SQLite accepts.
 */
class DefaultFindingMarkRepositoryTest {
    private val dao = FakeFindingMarkDao()
    private var truncations = 0
    private val wal = WalTruncation {
        truncations++
        true
    }

    private fun mark(id: String, status: MarkStatus) =
        FindingMark(id, status, "signer", "evidence", LocalDate.of(2026, 10, 9))

    @Test
    fun marksRoundTrip() = runTest {
        val repository = DefaultFindingMarkRepository(dao, wal, StandardTestDispatcher(testScheduler))

        repository.save(mark("a", MarkStatus.REVIEWED))
        repository.save(mark("b", MarkStatus.DISMISSED))

        assertEquals(listOf(mark("a", MarkStatus.REVIEWED), mark("b", MarkStatus.DISMISSED)), repository.marks())
        assertEquals(listOf(0, 1), dao.rows.values.map { it.status })
        assertEquals(LocalDate.of(2026, 10, 9).toEpochDay(), dao.rows.getValue("a").markedOn)
    }

    /** V0.7 schema 3 (OD-071): the marked classification and evidence kinds, by name; null stays null (before V0.7). */
    @Test
    fun schema3ColumnsRoundTripAndUnknownValuesAreUnknown() = runTest {
        val repository = DefaultFindingMarkRepository(dao, wal, StandardTestDispatcher(testScheduler))
        val v07 = mark("a", MarkStatus.REVIEWED).copy(
            classification = Classification.SUSPICIOUS,
            evidenceKinds = setOf(EvidenceKind.SPECIAL_ACCESS_ENABLED, EvidenceKind.INSTALL_SOURCE),
        )

        repository.save(v07)
        repository.save(mark("b", MarkStatus.DISMISSED))

        assertEquals("SUSPICIOUS", dao.rows.getValue("a").classification)
        assertEquals("INSTALL_SOURCE,SPECIAL_ACCESS_ENABLED", dao.rows.getValue("a").evidenceKinds)
        assertEquals(null, dao.rows.getValue("b").classification)
        assertEquals(null, dao.rows.getValue("b").evidenceKinds)
        assertEquals(listOf(v07, mark("b", MarkStatus.DISMISSED)), repository.marks())

        dao.rows["c"] = FindingMarkEntity("c", 0, "s", "e", 0, classification = "LATER", evidenceKinds = "A_LATER_KIND")
        dao.rows["d"] = FindingMarkEntity("d", 1, "s", "e", 0, classification = "INFORMATIONAL", evidenceKinds = "")
        val read = repository.marks().associateBy { it.findingId }
        assertEquals("an unknown value is unknown, the mark stays", null, read.getValue("c").classification)
        assertEquals(null, read.getValue("c").evidenceKinds)
        assertEquals(emptySet<EvidenceKind>(), read.getValue("d").evidenceKinds)
    }

    @Test
    fun unknownStatusIsIgnored() = runTest {
        dao.rows["x"] = FindingMarkEntity("x", status = 7, "signer", "evidence", 0)

        assertTrue(DefaultFindingMarkRepository(dao, wal, StandardTestDispatcher(testScheduler)).marks().isEmpty())
    }

    @Test
    fun manyIdsAreRemovedInChunks() = runTest {
        val repository = DefaultFindingMarkRepository(dao, wal, StandardTestDispatcher(testScheduler))
        val ids = (0 until 1_201).map { "id$it" }
        ids.forEach { dao.rows[it] = FindingMarkEntity(it, 0, "s", "e", 0) }

        repository.remove(ids + ids.first())

        assertTrue(dao.rows.isEmpty())
        assertEquals(listOf(500, 500, 201), dao.removeCalls)
    }

    /** Step 9b: reset deletes every row, then truncates the WAL once. */
    @Test
    fun removeAllEmptiesTheTableThenTruncatesTheWal() = runTest {
        dao.rows["a"] = FindingMarkEntity("a", 0, "s", "e", 0)

        DefaultFindingMarkRepository(dao, wal, StandardTestDispatcher(testScheduler)).removeAll()

        assertTrue(dao.rows.isEmpty())
        assertEquals(1, truncations)
    }

    /** A blocked checkpoint does not undo the reset. */
    @Test
    fun blockedTruncationStillDeletesTheRows() = runTest {
        dao.rows["a"] = FindingMarkEntity("a", 0, "s", "e", 0)

        DefaultFindingMarkRepository(dao, { false }, StandardTestDispatcher(testScheduler)).removeAll()

        assertTrue(dao.rows.isEmpty())
    }

    private class FakeFindingMarkDao : FindingMarkDao {
        val rows = sortedMapOf<String, FindingMarkEntity>()
        val removeCalls = mutableListOf<Int>()

        override suspend fun all(): List<FindingMarkEntity> = rows.values.toList()

        override suspend fun save(mark: FindingMarkEntity) {
            rows[mark.findingId] = mark
        }

        override suspend fun remove(findingIds: List<String>): Int {
            removeCalls += findingIds.size
            return findingIds.count { rows.remove(it) != null }
        }

        override suspend fun deleteAll(): Int = rows.size.also { rows.clear() }

        override suspend fun count(): Int = rows.size
    }
}
