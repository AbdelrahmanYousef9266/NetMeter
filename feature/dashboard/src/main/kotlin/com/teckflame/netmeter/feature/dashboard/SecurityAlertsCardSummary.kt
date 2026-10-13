package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts

/**
 * The Security Alerts card's summary (UI-SCR-001 V0.7, V0.7 Plan §7.3, OD-072): from the **last checks of this
 * process** only (`AlertSession`); the dashboard never starts a check. Counts only: no badge, no dot, no colour.
 */
sealed interface SecurityAlertsCardSummary {
    /**
     * No app scan has a result in this process (a network check alone is not enough: the card never says "No
     * findings" before the apps were checked): "Check your apps and network".
     */
    data object NotChecked : SecurityAlertsCardSummary

    /** The alert center's counts: active findings by classification, and marked findings. */
    data class Counts(val reviewRecommended: Int, val forYourInformation: Int, val marked: Int) :
        SecurityAlertsCardSummary

    /** One summary text with its count (null for a text without one). */
    data class Part(@param:StringRes val text: Int, val count: Int? = null)

    companion object {
        fun of(alerts: SecurityAlerts?): SecurityAlertsCardSummary = if (alerts == null || !alerts.appsChecked) {
            NotChecked
        } else {
            Counts(alerts.reviewRecommended, alerts.forYourInformation, alerts.reviewed + alerts.dismissed)
        }
    }
}

/**
 * The card's lines, the same counts as the alert center's sections: "Review recommended ({n})", "For your
 * information ({n})", "Reviewed or dismissed ({n})", or "No findings from NetMeter's checks"; before any check
 * "Check your apps and network". No warning words.
 */
internal fun SecurityAlertsCardSummary.parts(): List<SecurityAlertsCardSummary.Part> = when (this) {
    SecurityAlertsCardSummary.NotChecked ->
        listOf(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_not_checked))

    is SecurityAlertsCardSummary.Counts -> if (reviewRecommended + forYourInformation + marked == 0) {
        listOf(SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_no_findings))
    } else {
        listOfNotNull(
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_review, reviewRecommended)
                .takeIf { reviewRecommended > 0 },
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_info, forYourInformation)
                .takeIf { forYourInformation > 0 },
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_marked, marked)
                .takeIf { marked > 0 },
        )
    }
}
