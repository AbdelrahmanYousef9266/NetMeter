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

// NEGATIVE TEST (V0.9 step 10, TC-V09-014 case 01, must fail; never merge): a JobScheduler use in a main source set.
internal fun negativeJobScheduler(context: android.content.Context): android.app.job.JobScheduler? =
    context.getSystemService(android.app.job.JobScheduler::class.java)
