package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.baseline.AnchorRules
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.time.Clock
import javax.inject.Inject

/**
 * "Reset what NetMeter learned" for one app (FR-BASELINE-004, V0.9 Plan §2, §7; step 8): the app's baseline anchor
 * moves to today with reason `reset` and the signer known now (`AnchorRules.reset`). The history itself is kept.
 * B-01 then counts the app as learning until 14 covered days on or after today exist; its B-01 finding disappears at
 * the next complete scan (the screens start one right after, owner decision for step 8). No undo. Nothing is logged.
 */
class ResetBaselineUseCase @Inject constructor(
    private val anchors: BaselineAnchorRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(app: InstalledApp) {
        val today = clock.now().atZone(clock.zone()).toLocalDate()
        anchors.save(listOf(AnchorRules.reset(app.packageName, app.signerDigest, today)))
    }
}
