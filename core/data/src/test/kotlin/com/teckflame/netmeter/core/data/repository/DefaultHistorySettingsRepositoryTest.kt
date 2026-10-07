package com.teckflame.netmeter.core.data.repository

import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * TC-V04-005 (FR-APP-004): settings in a real Preferences DataStore file (temporary folder). A corrupt file gives
 * the defaults and never an error; unknown values fall back to defaults.
 */
class DefaultHistorySettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = File(folder.root, DefaultHistorySettingsRepository.FILE_NAME)

    private fun TestScope.repository() =
        DefaultHistorySettingsRepository(createHistorySettingsDataStore(backgroundScope, { NOW }) { file })

    @Test
    fun noFileGivesTheDefaults() = runTest {
        val settings = repository().current()

        assertEquals(HistorySettings(), settings)
        assertEquals(RetentionPeriod.DAYS_90, settings.retention)
    }

    @Test
    fun settingsSurviveANewInstanceOnTheSameFile() = runTest {
        val written = HistorySettings(
            retention = RetentionPeriod.DAYS_365,
            historyStart = Instant.parse("2026-10-07T16:00:00Z"),
            copied = CopiedRange(LocalDate.of(2026, 7, 9), LocalDate.of(2026, 10, 6)),
            copyFloor = Instant.parse("2026-10-01T00:00:00Z"),
        )
        val firstScope = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
        DefaultHistorySettingsRepository(
            createHistorySettingsDataStore(firstScope, { NOW }) { file },
        ).update { written }
        firstScope.coroutineContext[Job]!!.cancelAndJoin() // like a process restart: the first instance is gone

        val second = DefaultHistorySettingsRepository(createHistorySettingsDataStore(backgroundScope, { NOW }) { file })

        assertEquals(written, second.current())
    }

    @Test
    fun updateReplacesTheWholeSettings() = runTest {
        val repository = repository()
        repository.update { it.copy(retention = RetentionPeriod.DAYS_30, historyStart = Instant.EPOCH) }

        repository.update { HistorySettings(historyStart = Instant.parse("2026-10-07T16:00:00Z")) }

        assertEquals(HistorySettings(historyStart = Instant.parse("2026-10-07T16:00:00Z")), repository.current())
    }

    /**
     * A corrupt file is replaced fail-safe (OD-037): defaults plus a copy-only floor of now, no exception, and writing
     * works afterwards.
     */
    @Test
    fun corruptFileGivesFailSafeDefaultsAndCanBeWrittenAgain() = runTest {
        file.writeBytes(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F, 0x00, 0x7F, 0x80.toByte()))
        val repository = repository()

        assertEquals(HistorySettings(copyFloor = NOW), repository.current())

        repository.update { it.copy(retention = RetentionPeriod.DAYS_30) }
        assertEquals(RetentionPeriod.DAYS_30, repository.current().retention)
    }

    @Test
    fun unknownOrIncompleteValuesFallBackToDefaults() {
        val preferences = mutablePreferencesOf(
            stringPreferencesKey("retention") to "DAYS_7",
            longPreferencesKey("copied_from_epoch_day") to 20_000L, // "through" missing
        )

        assertEquals(HistorySettings(), DefaultHistorySettingsRepository.toSettings(preferences))
    }

    @Test
    fun reversedCopiedRangeIsIgnored() {
        val preferences = mutablePreferencesOf(
            longPreferencesKey("copied_from_epoch_day") to 20_010L,
            longPreferencesKey("copied_through_epoch_day") to 20_000L,
        )

        assertEquals(null, DefaultHistorySettingsRepository.toSettings(preferences).copied)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-10-10T16:00:00Z")
    }
}
