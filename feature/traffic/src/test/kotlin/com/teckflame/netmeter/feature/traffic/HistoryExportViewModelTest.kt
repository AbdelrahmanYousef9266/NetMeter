package com.teckflame.netmeter.feature.traffic

import androidx.lifecycle.SavedStateHandle
import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.usecase.ExportUsageHistoryUseCase
import com.teckflame.netmeter.core.testing.MainDispatcherRule
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * TC-V04-011 (FR-TRAFFIC-008, OD-035): the warning comes first; cancelling it or the file picker writes nothing; the
 * CSV goes only to the picked document, with names looked up at export time; the result is shown once.
 */
class HistoryExportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("America/New_York")

    // 23:30 local on 2026-10-07 is already 2026-10-08 in UTC: the file name uses the local date.
    private val clock = FakeClock(now = LocalDateTime.parse("2026-10-07T23:30").atZone(zone).toInstant(), zone = zone)
    private val history = FakeUsageHistoryRepository()
    private val written = mutableListOf<Pair<String, String>>()
    private var writeFailure: Exception? = null
    private var writeGate: CompletableDeferred<Unit>? = null
    private var savedState = SavedStateHandle()
    private val viewModel by lazy {
        HistoryExportViewModel(
            savedState = savedState,
            exportHistory = ExportUsageHistoryUseCase(history),
            names = { key ->
                when (key) {
                    AppKey.Package("com.example.browser") -> "Browser"
                    is AppKey.Package -> key.packageName
                    is AppKey.Category -> "Removed app"
                }
            },
            writer = { target, text ->
                writeGate?.await()
                writeFailure?.let { throw it }
                written += target to text
            },
            clock = clock,
        )
    }

    private suspend fun store() {
        val day = LocalDate.of(2026, 10, 6)
        fun app(key: AppKey) = DailyAppUsage(day, key, UsageNetwork.WIFI, ByteCounts(10, 1), ByteCounts.ZERO)
        history.replaceDay(
            DayRecord(
                day,
                listOf(
                    app(AppKey.Package("com.example.browser")),
                    app(AppKey.Package("com.example.gone")),
                    app(AppKey.Category(AppCategory.REMOVED_APP)),
                ),
                emptyList(),
            ),
        )
    }

    @Test
    fun warningFirstThenThePickerWithTodaysLocalDate() = runTest {
        viewModel.onExport()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.confirming)

        val name = viewModel.onConfirm()
        advanceUntilIdle()

        assertEquals("netmeter-usage-history-2026-10-07.csv", name)
        assertFalse(viewModel.uiState.value.confirming)
        assertTrue("nothing is written before a document is picked", written.isEmpty())
    }

    @Test
    fun cancellingTheWarningOrThePickerWritesNothing() = runTest {
        store()
        viewModel.onExport()
        viewModel.onDismiss()
        viewModel.onExport()
        viewModel.onConfirm()
        viewModel.onTargetChosen(null) // the picker was cancelled
        advanceUntilIdle()

        assertTrue(written.isEmpty())
        assertNull(viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.confirming)
    }

    @Test
    fun writesTheCsvToThePickedDocumentWithCurrentNames() = runTest {
        store()
        viewModel.onConfirm()
        viewModel.onTargetChosen("content://picked/doc")
        advanceUntilIdle()

        val (target, text) = written.single()
        assertEquals("content://picked/doc", target)
        val apps = text.split("\r\n").drop(1).filter { it.isNotEmpty() }.map { it.split(",").take(3) }
        assertEquals(
            listOf(
                listOf("2026-10-06", "Browser", "com.example.browser"),
                listOf("2026-10-06", "Removed app", ""),
                listOf("2026-10-06", "com.example.gone", "com.example.gone"),
            ),
            apps,
        )
        assertEquals(ExportMessage.EXPORTED, viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.inProgress)

        viewModel.onMessageShown()
        advanceUntilIdle()
        assertNull("the result is shown once", viewModel.uiState.value.message)
    }

    @Test
    fun aFailedWriteIsReported() = runTest {
        store()
        writeFailure = IOException("disk full")

        viewModel.onTargetChosen("content://picked/doc")
        advanceUntilIdle()

        assertEquals(ExportMessage.FAILED, viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.inProgress)
    }

    @Test
    fun aFailedReadIsReported() = runTest {
        store()
        history.readFailure = IllegalStateException("database error")

        viewModel.onTargetChosen("content://picked/doc")
        advanceUntilIdle()

        assertEquals(ExportMessage.FAILED, viewModel.uiState.value.message)
        assertTrue(written.isEmpty())
    }

    /** While the file is written: busy, a second document or a second Export is ignored; then done. */
    @Test
    fun anExportCannotBeStartedTwice() = runTest {
        store()
        val gate = CompletableDeferred<Unit>()
        writeGate = gate

        viewModel.onTargetChosen("content://picked/first")
        advanceUntilIdle()
        assertTrue("busy while writing", viewModel.uiState.value.inProgress)

        viewModel.onTargetChosen("content://picked/second")
        viewModel.onExport()
        advanceUntilIdle()
        assertFalse("no warning while busy", viewModel.uiState.value.confirming)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("content://picked/first"), written.map { it.first })
        assertFalse(viewModel.uiState.value.inProgress)
        assertEquals(ExportMessage.EXPORTED, viewModel.uiState.value.message)
    }

    /** The warning is still shown after process death. */
    @Test
    fun warningSurvivesProcessDeath() = runTest {
        savedState = SavedStateHandle(mapOf(HistoryExportViewModel.KEY_CONFIRMING to true))

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.confirming)
    }
}
