package com.teckflame.netmeter.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.File

/**
 * V0.7 step 11d: one settings DataStore per file and process, however often Hilt builds the singleton component (every
 * Hilt test does): the factory runs once per file, and every caller gets that instance.
 */
class SettingsDataStoreHolderTest {
    private var created = 0

    private fun store(): DataStore<Preferences> {
        created++
        return object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(emptyPreferences())

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
                transform(emptyPreferences())
        }
    }

    @Test
    fun theSameFileGivesTheSameInstanceAndCreatesItOnce() {
        val file = File("holder-test-same-${System.nanoTime()}.preferences_pb")

        val first = SettingsDataStoreHolder.getOrCreate(file, ::store)
        val second = SettingsDataStoreHolder.getOrCreate(file, ::store)

        assertSame(first, second)
        assertEquals(1, created)
    }

    @Test
    fun anotherFileGetsItsOwnInstance() {
        val stamp = System.nanoTime()

        val one = SettingsDataStoreHolder.getOrCreate(File("holder-test-a-$stamp.preferences_pb"), ::store)
        val two = SettingsDataStoreHolder.getOrCreate(File("holder-test-b-$stamp.preferences_pb"), ::store)

        assertNotSame(one, two)
        assertEquals(2, created)
    }
}
