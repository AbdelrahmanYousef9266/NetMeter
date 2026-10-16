package com.teckflame.netmeter.feature.alerts

import com.teckflame.netmeter.core.domain.model.appsecurity.MarkStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction

/** The alert detail's user events. */
internal data class AlertDetailActions(
    val onNavigateUp: () -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onAction: (UserAction) -> Unit = {},
    val onMark: (MarkStatus) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onBaselineResetCancelled: () -> Unit = {},
    val onBaselineResetConfirmed: () -> Unit = {},
)

// NEGATIVE TEST (V0.9 step 10, TC-V09-014 case 11, must fail; never merge): WorkManager by reflection, by name.
internal fun negativeReflection(): Class<*>? = runCatching { Class.forName("androidx.work.WorkManager") }.getOrNull()
