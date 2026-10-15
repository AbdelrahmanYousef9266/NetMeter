package com.teckflame.netmeter.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V09-008 (V0.9, schema 4, OD-093, OD-096): the anchors and first-seen times on Android's framework SQLite
 * (in-memory database): one anchor per app key, replaced by a save; a first-seen time never moves; removes and
 * Delete all.
 */
@RunWith(AndroidJUnit4::class)
class BaselineStateDaoTest {
    private val database = Room.inMemoryDatabaseBuilder<NetMeterDatabase>(
        InstrumentationRegistry.getInstrumentation().targetContext,
    ).setDriver(AndroidSQLiteDriver()).build()
    private val dao = database.baselineStateDao()

    @After
    fun close() {
        database.close()
    }

    @Test
    fun anAnchorIsReplacedAndRemovedByAppKey(): Unit = runTest {
        dao.saveAnchors(listOf(BaselineAnchorEntity("pkg:a", 10, null, "first")))
        dao.saveAnchors(listOf(BaselineAnchorEntity("pkg:b", 11, "s", "first")))
        dao.saveAnchors(listOf(BaselineAnchorEntity("pkg:a", 20, "s2", "signer")))

        assertEquals(
            listOf(BaselineAnchorEntity("pkg:a", 20, "s2", "signer"), BaselineAnchorEntity("pkg:b", 11, "s", "first")),
            dao.anchors(),
        )
        assertEquals(1, dao.removeAnchors(listOf("pkg:b", "pkg:none")))
        assertEquals(listOf("pkg:a"), dao.anchors().map { it.appKey })
    }

    @Test
    fun aFirstSeenTimeNeverMoves(): Unit = runTest {
        dao.addSeen(listOf(SeenFindingEntity(ID_A, 100), SeenFindingEntity(ID_B, 100)))
        dao.addSeen(listOf(SeenFindingEntity(ID_A, 999), SeenFindingEntity(ID_C, 200)))

        assertEquals(
            listOf(SeenFindingEntity(ID_A, 100), SeenFindingEntity(ID_B, 100), SeenFindingEntity(ID_C, 200)),
            dao.seen(),
        )
        assertEquals(1, dao.removeSeen(listOf(ID_B)))
        assertEquals(listOf(ID_A, ID_C), dao.seen().map { it.findingId })
    }

    @Test
    fun deleteAllEmptiesBothTables(): Unit = runTest {
        dao.saveAnchors(listOf(BaselineAnchorEntity("pkg:a", 10, null, "reset")))
        dao.addSeen(listOf(SeenFindingEntity(ID_A, 100)))

        dao.deleteAll()

        assertEquals(emptyList<BaselineAnchorEntity>(), dao.anchors())
        assertEquals(emptyList<SeenFindingEntity>(), dao.seen())
    }

    private companion object {
        val ID_A = "a".repeat(64)
        val ID_B = "b".repeat(64)
        val ID_C = "c".repeat(64)
    }
}
