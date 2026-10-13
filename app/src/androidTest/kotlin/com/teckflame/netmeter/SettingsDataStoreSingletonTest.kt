package com.teckflame.netmeter

import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters
import javax.inject.Inject

/**
 * V0.7 step 11d (guard): two Hilt tests in a row, each with its **own** singleton component, both read the settings
 * through the real graph. Before the fix the second component made a second settings DataStore on the same file and
 * its first read failed ("multiple DataStores active for the same file", as `DeleteAllResetsScanTest` on CI); now
 * every component gets the process's one instance (`SettingsDataStoreHolder`; its identity is checked on the JVM by
 * `SettingsDataStoreHolderTest`). Read only: nothing is written.
 */
@HiltAndroidTest
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class SettingsDataStoreSingletonTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var settings: HistorySettingsRepository

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun readSettings() = runBlocking {
        val read = settings.settings().first()
        reads += read
        assertEquals("every component reads the same settings", reads.first(), read)
    }

    @Test
    fun a_firstComponentReadsTheSettings() = readSettings()

    @Test
    fun b_secondComponentReadsTheSettingsToo() = readSettings()

    private companion object {
        /** What each test read (a static: each test has its own instance of this class). */
        val reads = mutableListOf<Any>()
    }
}
