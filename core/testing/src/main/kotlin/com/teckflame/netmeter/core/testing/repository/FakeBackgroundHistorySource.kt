package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.correlation.BackgroundHistory
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationWindow
import com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource

/**
 * The history port for tests (V0.7 step 8). [history] gives the answer for a window; by default no Usage Access, so
 * the correlation rules emit nothing, as on a phone without it. [reads] lists the windows asked for.
 */
class FakeBackgroundHistorySource(
    var history: (CorrelationWindow) -> BackgroundHistory = { BackgroundHistory.NoUsageAccess },
) : BackgroundHistorySource {
    val reads = mutableListOf<CorrelationWindow>()

    override suspend fun read(window: CorrelationWindow): BackgroundHistory {
        reads += window
        return history(window)
    }
}
