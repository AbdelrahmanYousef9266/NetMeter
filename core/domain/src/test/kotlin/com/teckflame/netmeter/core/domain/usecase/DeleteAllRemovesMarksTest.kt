package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.model.ui.UiHints
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/**
 * TC-V05-023 (FR-APP-005, NFR-PRIVACY-008, PRIV-CTRL-005, OD-046, RISK-049): Delete all removes every finding mark,
 * after the history-start cutoff is written and before the history is deleted (the history delete then erases both
 * from the database files).
 */
class DeleteAllRemovesMarksTest {
    private val clock = FakeClock()
    private val steps = mutableListOf<String>()
    private val history = FakeUsageHistoryRepository()
    private val settings = FakeHistorySettingsRepository()
    private val marks = FakeFindingMarkRepository(
        listOf(
            FindingMark("a".repeat(HEX), MarkStatus.REVIEWED, "signer", "evidence", LocalDate.of(2026, 10, 9)),
            FindingMark("b".repeat(HEX), MarkStatus.DISMISSED, "signer", "evidence", LocalDate.of(2026, 10, 9)),
        ),
    )

    private val recordingHistory = object : UsageHistoryRepository by history {
        override suspend fun deleteAll() {
            steps += "history"
            history.deleteAll()
        }
    }
    private val recordingSettings = object : HistorySettingsRepository by settings {
        override suspend fun update(transform: (HistorySettings) -> HistorySettings) {
            steps += "cutoff"
            settings.update(transform)
        }
    }
    private val recordingMarks = object : FindingMarkRepository by marks {
        override suspend fun removeAll() {
            steps += "marks"
            marks.removeAll()
        }
    }

    @Test
    fun deleteAllRemovesEveryMarkBetweenTheCutoffAndTheHistory() = runTest {
        DeleteAllDataUseCase(recordingHistory, recordingSettings, recordingMarks, clock)()

        assertTrue(marks.current.isEmpty())
        assertEquals(listOf("cutoff", "marks", "history"), steps)
        assertEquals(clock.now, settings.value.historyStart)
    }

    /** TC-V09-008 (OD-096): the last visit goes in the cutoff write itself; the other settings are reset as before. */
    @Test
    fun deleteAllClearsTheLastVisitInTheCutoffWrite() = runTest {
        settings.update { it.copy(alertsLastVisit = clock.now.minusSeconds(60)) }
        steps.clear()

        DeleteAllDataUseCase(recordingHistory, recordingSettings, recordingMarks, clock)()

        assertEquals(null, settings.value.alertsLastVisit)
        assertEquals(listOf("cutoff", "marks", "history"), steps)
    }

    /**
     * TC-V096-008 (V0.96 UX-06, UX-07, RISK-090): the UI-only values (the "What NetLucid checks" cards, the privacy
     * card) are reset in the cutoff write too, so the explanations show again as on a fresh install.
     */
    @Test
    fun deleteAllResetsTheUiHintsInTheCutoffWrite() = runTest {
        settings.update {
            it.copy(
                ui = UiHints()
                    .afterOpening(ChecksScreen.APP_SECURITY)
                    .withChoice(ChecksScreen.NETWORK_SECURITY, expanded = false)
                    .afterPrivacyCardShown(),
            )
        }
        steps.clear()

        DeleteAllDataUseCase(recordingHistory, recordingSettings, recordingMarks, clock)()

        assertEquals(UiHints(), settings.value.ui)
        assertEquals(listOf("cutoff", "marks", "history"), steps)
    }

    @Test
    fun failingMarkDeleteLeavesTheHistoryForARetry() = runTest {
        val failing = object : FindingMarkRepository by marks {
            override suspend fun removeAll() = throw IOException("disk error")
        }

        val outcome = runCatching { DeleteAllDataUseCase(recordingHistory, recordingSettings, failing, clock)() }

        assertTrue(outcome.exceptionOrNull() is IOException)
        assertEquals("cutoff written first, history not touched", listOf("cutoff"), steps)
        assertEquals(2, marks.current.size)
    }

    private companion object {
        const val HEX = 64
    }
}
