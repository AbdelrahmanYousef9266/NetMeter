package com.teckflame.netmeter.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V05-009 (storage part; OD-046): marks are stored one per finding id, replaced, removed by id (in any number),
 * and removed all at once. Uses an in-memory database in the test APK.
 */
@RunWith(AndroidJUnit4::class)
class FindingMarkDaoTest {
    private lateinit var database: NetMeterDatabase
    private lateinit var dao: FindingMarkDao

    @Before
    fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder<NetMeterDatabase>(context).setDriver(AndroidSQLiteDriver()).build()
        dao = database.findingMarkDao()
    }

    @After
    fun close() {
        database.close()
    }

    private fun mark(id: Char, status: Int = 0, signer: String = "signer") =
        FindingMarkEntity(id.toString().repeat(HEX), status, signer, "evidence", DAY)

    @Test
    fun saveReplacesTheMarkOfTheSameFinding() = runTest {
        dao.save(mark('a'))
        dao.save(mark('a', status = 1, signer = "other"))

        assertEquals(listOf(mark('a', status = 1, signer = "other")), dao.all())
    }

    @Test
    fun removeByIdAndRemoveAll() = runTest {
        listOf('a', 'b', 'c').forEach { dao.save(mark(it)) }

        assertEquals(2, dao.remove(listOf("a".repeat(HEX), "c".repeat(HEX), "z".repeat(HEX))))
        assertEquals(listOf(mark('b')), dao.all())
        assertEquals(1, dao.deleteAll())
        assertEquals(0, dao.count())
    }

    private companion object {
        const val HEX = 64
        const val DAY = 20_370L
    }
}
