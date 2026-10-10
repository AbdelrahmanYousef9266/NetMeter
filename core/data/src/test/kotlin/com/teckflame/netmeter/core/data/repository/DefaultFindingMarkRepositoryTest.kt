package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.FindingMarkDao
import com.teckflame.netmeter.core.database.FindingMarkEntity
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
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
