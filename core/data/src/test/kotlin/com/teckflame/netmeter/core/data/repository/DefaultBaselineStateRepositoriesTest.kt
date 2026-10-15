package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.BaselineAnchorEntity
import com.teckflame.netmeter.core.database.BaselineStateDao
import com.teckflame.netmeter.core.database.SeenFindingEntity
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * TC-V09-008 (V0.9 step 6, OD-093, OD-096): the anchors and first-seen times map to schema 4's rows (app key
 * `pkg:<package>`, reason `first`/`reset`/`signer`, epoch milliseconds), unreadable rows are ignored; the last visit is
 * `alerts_last_visit_epoch_millis` in the settings DataStore, survives the other settings' writes, and Delete all's
 * defaults clear it.
 */
class DefaultBaselineStateRepositoriesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dao = MemoryBaselineStateDao()

    private fun TestScope.anchors() = DefaultBaselineAnchorRepository(dao, StandardTestDispatcher(testScheduler))

    private fun TestScope.seen() = DefaultSeenFindingRepository(dao, StandardTestDispatcher(testScheduler))

    @Test
    fun anchorsAreStoredByHistoryKeyWithTheirReason() = runTest {
        val repository = anchors()
        val first = BaselineAnchor("test.app.a", LocalDate.of(2026, 8, 1), null, AnchorReason.FIRST)
        val signer = BaselineAnchor("test.app.b", LocalDate.of(2026, 10, 14), "s2", AnchorReason.SIGNER)
        repository.save(listOf(first))
        repository.save(listOf(signer))
        repository.save(listOf(first.copy(day = LocalDate.of(2026, 10, 14), reason = AnchorReason.RESET)))

        assertEquals(
            listOf(
                BaselineAnchorEntity("pkg:test.app.a", LocalDate.of(2026, 10, 14).toEpochDay(), null, "reset"),
                BaselineAnchorEntity("pkg:test.app.b", LocalDate.of(2026, 10, 14).toEpochDay(), "s2", "signer"),
            ),
            dao.anchors(),
        )
        // A category key is never written; ignored when read.
        dao.saveAnchors(listOf(BaselineAnchorEntity("cat:SYSTEM_COMPONENT", 1, null, "first")))
        dao.saveAnchors(listOf(BaselineAnchorEntity("pkg:test.app.c", 1, null, "later"))) // unknown reason: ignored
        assertEquals(listOf("test.app.a", "test.app.b"), repository.anchors().map { it.packageName })

        repository.remove(listOf("test.app.a", "test.app.none"))
        assertEquals(listOf(signer), repository.anchors())
    }

    @Test
    fun aFirstSeenTimeIsKeptWhenAddedAgain() = runTest {
        val repository = seen()
        val t1 = Instant.parse("2026-10-14T08:00:00Z")
        repository.add(mapOf(ID_A to t1, ID_B to t1))
        repository.add(mapOf(ID_A to t1.plusSeconds(3_600)))
        repository.remove(listOf(ID_B))

        assertEquals(mapOf(ID_A to t1), repository.firstSeen())
    }

    @Test
    fun theLastVisitLivesInTheSettingsDataStore() = runTest {
        val file = File(folder.root, DefaultHistorySettingsRepository.FILE_NAME)
        val dataStore = createHistorySettingsDataStore(backgroundScope, { NOW }) { file }
        val settings = DefaultHistorySettingsRepository(dataStore)
        val visits = DefaultAlertsVisitRepository(settings)
        assertNull(visits.lastVisit())

        visits.setLastVisit(NOW)
        settings.update { it.copy(retention = RetentionPeriod.DAYS_30) } // another setting's write keeps it
        assertEquals(NOW, visits.lastVisit())
        assertEquals(NOW, settings.current().alertsLastVisit)

        settings.update { HistorySettings(historyStart = NOW) } // Delete all's write
        assertNull(visits.lastVisit())
    }

    /** An in-memory [BaselineStateDao] with Room's conflict rules (REPLACE for anchors, IGNORE for first-seen). */
    private class MemoryBaselineStateDao : BaselineStateDao() {
        private val anchorRows = sortedMapOf<String, BaselineAnchorEntity>()
        private val seenRows = sortedMapOf<String, SeenFindingEntity>()

        override suspend fun anchors(): List<BaselineAnchorEntity> = anchorRows.values.toList()

        override suspend fun saveAnchors(anchors: List<BaselineAnchorEntity>) {
            anchors.forEach { anchorRows[it.appKey] = it }
        }

        override suspend fun removeAnchors(appKeys: List<String>): Int = appKeys.count { anchorRows.remove(it) != null }

        override suspend fun seen(): List<SeenFindingEntity> = seenRows.values.toList()

        override suspend fun addSeen(rows: List<SeenFindingEntity>) {
            rows.forEach { seenRows.putIfAbsent(it.findingId, it) }
        }

        override suspend fun removeSeen(findingIds: List<String>): Int =
            findingIds.count { seenRows.remove(it) != null }

        override suspend fun deleteAllAnchors(): Int = anchorRows.size.also { anchorRows.clear() }

        override suspend fun deleteAllSeen(): Int = seenRows.size.also { seenRows.clear() }
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-10-14T12:00:00Z")
        val ID_A = "a".repeat(64)
        val ID_B = "b".repeat(64)
    }
}
