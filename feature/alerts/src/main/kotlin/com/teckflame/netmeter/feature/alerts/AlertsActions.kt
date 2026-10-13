package com.teckflame.netmeter.feature.alerts

/** The alert center's user events. */
internal data class AlertsActions(
    val onNavigateUp: () -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onAreaFilter: (AreaFilter) -> Unit = {},
    val onClassificationFilter: (ClassificationFilter) -> Unit = {},
    val onToggleSection: (AlertSection) -> Unit = {},
    val onToggleLimits: () -> Unit = {},
    val onOpenAlert: (findingId: String) -> Unit = {},
)
