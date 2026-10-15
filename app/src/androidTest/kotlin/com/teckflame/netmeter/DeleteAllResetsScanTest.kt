package com.teckflame.netmeter

import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.SeenFindingRepository
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * TC-V05-023 (V0.5 step 12), on the real Hilt graph: Delete all forgets the process's one in-memory app scan, the
 * same [AppScanSession] instance that App Security, Privacy Monitor, and the dashboard read. Runs on the test
 * device's own installed apps; the deleted data is the test app's own.
 */
@HiltAndroidTest
class DeleteAllResetsScanTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var session: AppScanSession

    @Inject
    lateinit var deleteAllData: DeleteAllDataUseCase

    @Inject
    lateinit var anchors: BaselineAnchorRepository

    @Inject
    lateinit var seen: SeenFindingRepository

    @Inject
    lateinit var visits: AlertsVisitRepository

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun deleteAllForgetsTheInMemoryScan() = runBlocking {
        assertTrue(session.scan() is DomainResult.Success)
        assertNotNull(session.latest.value)

        deleteAllData()

        assertNull(session.latest.value)
    }

    /**
     * TC-V09-008 (V0.9 step 6), on the same real graph: Delete all also clears the schema 4 anchors and first-seen
     * times and the last visit in the settings DataStore. Synthetic package name and finding id only.
     */
    @Test
    fun deleteAllClearsAnchorsFirstSeenTimesAndTheLastVisit() = runBlocking {
        val at = Instant.parse("2026-10-14T12:00:00Z")
        val anchor = BaselineAnchor("test.deleteall.anchor", LocalDate.of(2026, 10, 1), null, AnchorReason.FIRST)
        anchors.save(listOf(anchor))
        seen.add(mapOf("d".repeat(64) to at))
        visits.setLastVisit(at)

        deleteAllData()

        assertTrue(anchors.anchors().isEmpty())
        assertTrue(seen.firstSeen().isEmpty())
        assertNull(visits.lastVisit())
    }
}
