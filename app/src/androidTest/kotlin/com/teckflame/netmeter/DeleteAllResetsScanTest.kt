package com.teckflame.netmeter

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
}
