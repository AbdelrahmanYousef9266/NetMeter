package com.teckflame.netmeter.feature.alerts

import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.AlertArea
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.findingui.app.UiPlural
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.findingui.app.learningStatus
import com.teckflame.netmeter.core.findingui.app.statusText

/*
 * Security Alerts state (UI-SCR-060; FR-ALERT-001 as amended, OD-073). Pure functions, so the JVM tests check the
 * order, the filters, the sections, and the statuses without Android.
 */

/** The area filter: every finding, the apps' findings, or the network's. */
internal enum class AreaFilter { ALL, APPS, NETWORK }

/** The classification filter. */
internal enum class ClassificationFilter { ALL, REVIEW_RECOMMENDED, FOR_YOUR_INFORMATION }

/** The list's sections, in display order. */
internal enum class AlertSection { REVIEW_RECOMMENDED, FOR_YOUR_INFORMATION, REVIEWED, DISMISSED }

/** "Review recommended" is expanded at first; the other sections start collapsed. */
internal val DefaultExpandedSections: Set<AlertSection> = setOf(AlertSection.REVIEW_RECOMMENDED)

/** Whether the checks are running now and whether the last app scan failed; the last result stays meanwhile. */
internal data class CheckProgress(val checking: Boolean = false, val failed: Boolean = false)

/** One non-empty section: its alerts in the alert center's order, and whether it is expanded. */
internal data class SectionUi(val section: AlertSection, val alerts: List<Alert>, val expanded: Boolean)

internal sealed interface AlertsContent {
    /** Neither check has a result yet. */
    data object Loading : AlertsContent

    /** The app scan failed and there is no earlier result. */
    data object Error : AlertsContent

    /**
     * The last checks' alerts after the filters. [anyAlert] is whether the checks found anything at all (before the
     * filters), so the empty state can say "no findings" or "none match these filters". [correlationStatus] says why
     * NetMeter didn't compare access with data use (plan §3.4); shown unless the area filter is Network.
     * [networkChecked] is whether the network check saw a Wi-Fi network. [incompleteApps] (V0.7 step 11c) is how
     * many apps the last scan couldn't read fully: above 0 the screen says so and never shows "No findings".
     * V0.9 step 8: [learningStatus] (apps still learning their baseline; shown unless the area filter is Network) and
     * [newIds] (the alerts first seen since the previous visit, OD-096: they carry "New" during this visit).
     */
    data class Result(
        val sections: List<SectionUi>,
        val anyAlert: Boolean,
        val correlationStatus: UiText?,
        val networkChecked: Boolean,
        val progress: CheckProgress,
        val incompleteApps: Int = 0,
        val learningStatus: UiPlural? = null,
        val newIds: Set<String> = emptySet(),
    ) : AlertsContent
}

/** UI-SCR-060 state. The filters, the sections' state, and the limits card survive recreation and process death. */
internal data class AlertsUiState(
    val content: AlertsContent = AlertsContent.Loading,
    val area: AreaFilter = AreaFilter.ALL,
    val classification: ClassificationFilter = ClassificationFilter.ALL,
    val limitsExpanded: Boolean = true,
)

/** The section of [this] alert, or null for a finding no section shows (resolved, or not classified). */
internal fun Alert.section(): AlertSection? = when (finding.status) {
    FindingStatus.REVIEWED -> AlertSection.REVIEWED

    FindingStatus.DISMISSED -> AlertSection.DISMISSED

    FindingStatus.RESOLVED -> null

    FindingStatus.ACTIVE -> when (finding.classification) {
        Classification.SUSPICIOUS -> AlertSection.REVIEW_RECOMMENDED
        Classification.INFORMATIONAL -> AlertSection.FOR_YOUR_INFORMATION
        Classification.NORMAL, Classification.HIGH_RISK, Classification.CONFIRMED_THREAT -> null
    }
}

private fun Alert.matches(area: AreaFilter, classification: ClassificationFilter): Boolean {
    val inArea = when (area) {
        AreaFilter.ALL -> true
        AreaFilter.APPS -> this.area == AlertArea.APPS
        AreaFilter.NETWORK -> this.area == AlertArea.NETWORK
    }
    val inClass = when (classification) {
        ClassificationFilter.ALL -> true
        ClassificationFilter.REVIEW_RECOMMENDED -> finding.classification == Classification.SUSPICIOUS
        ClassificationFilter.FOR_YOUR_INFORMATION -> finding.classification == Classification.INFORMATIONAL
    }
    return inArea && inClass
}

/**
 * The list's content: [AlertsContent.Loading] until the app scan has a result, so that a network check alone (which
 * usually finishes first) never shows a list or the empty state before the apps were checked; then the result;
 * [AlertsContent.Error] when the scan failed with no earlier result.
 */
internal fun alertsContent(
    alerts: SecurityAlerts?,
    progress: CheckProgress,
    area: AreaFilter,
    classification: ClassificationFilter,
    expanded: Set<AlertSection>,
    newIds: Set<String> = emptySet(),
): AlertsContent = when {
    alerts != null && alerts.appsChecked -> alerts.toResult(area, classification, expanded, progress, newIds)
    progress.failed -> AlertsContent.Error
    else -> AlertsContent.Loading
}

/** The list after [area] and [classification]: non-empty sections in order, alerts in [SecurityAlerts] order. */
internal fun SecurityAlerts.toResult(
    area: AreaFilter,
    classification: ClassificationFilter,
    expanded: Set<AlertSection>,
    progress: CheckProgress,
    newIds: Set<String> = emptySet(),
): AlertsContent.Result {
    val shown = alerts.filter { it.matches(area, classification) }.groupBy { it.section() }
    val sections = AlertSection.entries.mapNotNull { section ->
        shown[section]?.takeIf { it.isNotEmpty() }?.let { SectionUi(section, it, section in expanded) }
    }
    return AlertsContent.Result(
        sections = sections,
        anyAlert = alerts.any { it.section() != null },
        correlationStatus = correlation
            ?.takeIf { area != AreaFilter.NETWORK }
            ?.let { it.status.statusText(it.storedDays) },
        networkChecked = networkChecked && onWifi,
        progress = progress,
        incompleteApps = incompleteApps,
        learningStatus = learningStatus(learningApps).takeIf { area != AreaFilter.NETWORK },
        newIds = newIds,
    )
}
