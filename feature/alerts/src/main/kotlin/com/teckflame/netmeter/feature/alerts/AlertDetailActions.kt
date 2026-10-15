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
