package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/** Forgets the process's in-memory app scan (Delete all, V0.5 step 12). */
fun interface InMemoryScanReset {
    fun reset()

    companion object {
        /** For callers without an app scan (tests of the history only). */
        val None = InMemoryScanReset {}
    }
}

/**
 * The one in-memory app scan of this process (V0.5 Plan §7, OD-047), shared by App Security and, from build step
 * 11, Privacy Monitor and the dashboard cards. Nothing here starts a scan by itself: a screen calls [scan] while it
 * is visible, in its own coroutine, so leaving the screen cancels the scan. Never two scans at once: a second
 * caller waits for the running scan and then scans again. Nothing is stored or logged; the result lives only as
 * long as the process (FR-APPSEC-004).
 */
@Singleton
class AppScanSession @Inject constructor(
    private val scanApps: ScanAppsUseCase,
    private val updateMarks: UpdateFindingMarksUseCase,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : InMemoryScanReset {
    private val running = Mutex()
    private val latestScan = MutableStateFlow<AppScan?>(null)

    /** Incremented by [reset]; a scan that started before a reset does not publish its (older) result. */
    private val generation = AtomicInteger()

    private val calls = AtomicInteger()

    /**
     * How many times [scan] was called in this process (V0.7 step 11e, phone checks: whether a screen scans twice);
     * a call that waits for a running scan counts too. In memory only.
     */
    val scanCalls: Int get() = calls.get()

    /** The last successful scan of this process, with the user's later marks applied; null before the first. */
    val latest: StateFlow<AppScan?> = latestScan.asStateFlow()

    /** Scans now, on the I/O dispatcher; a success replaces [latest], a failure keeps the previous result. */
    suspend fun scan(): DomainResult<AppScan> = withContext(ioDispatcher) {
        calls.incrementAndGet()
        running.withLock {
            val started = generation.get()
            scanApps().also { result ->
                if (result is DomainResult.Success && generation.get() == started) latestScan.value = result.value
            }
        }
    }

    /**
     * Forgets the result and its marks (Delete all): [latest] becomes null, so the screens scan anew and the
     * dashboard card says "Check the access your apps have". A scan running now does not bring the old result back.
     */
    override fun reset() {
        generation.incrementAndGet()
        latestScan.value = null
    }

    /** Stores [change] (OD-046) and applies it to [latest] at once, so the screens need no new scan. */
    suspend fun update(change: MarkChange) {
        updateMarks(change)
        val today = clock.now().atZone(clock.zone()).toLocalDate()
        latestScan.update { it?.withChange(change, today) }
    }
}

/**
 * [change] applied to this scan in memory, as the next scan would show it: a mark sets the finding's status and
 * its day; an undo or a reset makes the findings active again.
 */
fun AppScan.withChange(change: MarkChange, today: LocalDate): AppScan = when (change) {
    is MarkChange.Mark -> withStatus(setOf(change.finding.id), change.status.findingStatus)
        .copy(markedOn = markedOn + (change.finding.id to today), sinceMarked = sinceMarked - change.finding.id)

    is MarkChange.Unmark -> withStatus(setOf(change.findingId), FindingStatus.ACTIVE)
        .copy(markedOn = markedOn - change.findingId)

    MarkChange.ResetAll -> {
        val marked = apps.flatMap { it.findings }.filter { it.status.toMarkStatus() != null }.map { it.id }
        withStatus(marked.toSet(), FindingStatus.ACTIVE).copy(markedOn = emptyMap(), sinceMarked = emptyMap())
    }
}

private fun AppScan.withStatus(ids: Set<String>, status: FindingStatus): AppScan = copy(
    apps = apps.map { scanned ->
        scanned.copy(findings = scanned.findings.map { if (it.id in ids) it.withStatus(status) else it })
    },
)

/** The mark a finding status stands for, or null for an active (or resolved) finding. */
fun FindingStatus.toMarkStatus(): MarkStatus? = MarkStatus.entries.firstOrNull { it.findingStatus == this }
