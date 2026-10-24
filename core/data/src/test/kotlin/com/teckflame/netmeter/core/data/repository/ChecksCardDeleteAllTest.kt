package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.domain.model.ui.ChecksScreen
import com.teckflame.netmeter.core.domain.usecase.ChecksCardUseCase
import com.teckflame.netmeter.core.domain.usecase.DeleteAllDataUseCase
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

/**
 * TC-V096-008 (V0.96 UX-06, UX-07, RISK-090), end to end on a real settings DataStore file: a screen's "What NetLucid
 * checks" card is expanded on its first view and collapsed on the next; the dashboard's privacy card is seen once;
 * Delete all data resets both, so the explanations show again as on a fresh install, and the other screens' state
 * with them.
 */
class ChecksCardDeleteAllTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun deleteAllDataShowsTheExplanationsAgain() = runTest {
        val file = File(folder.root, DefaultHistorySettingsRepository.FILE_NAME)
        val settings = DefaultHistorySettingsRepository(
            createHistorySettingsDataStore(backgroundScope, { NOW }) { file },
        )
        val hints = DefaultUiHintsRepository(settings)
        val checksCard = ChecksCardUseCase(hints)
        val deleteAll = DeleteAllDataUseCase(
            FakeUsageHistoryRepository(),
            settings,
            FakeFindingMarkRepository(),
            FakeClock(),
        )

        assertTrue("first view", checksCard.open(ChecksScreen.SECURITY_ALERTS))
        assertFalse("then collapsed", checksCard.open(ChecksScreen.SECURITY_ALERTS))
        checksCard.choose(ChecksScreen.APP_SECURITY, expanded = false)
        hints.update { it.afterPrivacyCardShown() }

        deleteAll()

        assertTrue("first view again after Delete all", checksCard.open(ChecksScreen.SECURITY_ALERTS))
        assertTrue("the user's choice reset too", checksCard.open(ChecksScreen.APP_SECURITY))
        assertFalse("the privacy card in full again", settings.current().ui.privacyCardSeen)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-10-23T12:00:00Z")
    }
}
