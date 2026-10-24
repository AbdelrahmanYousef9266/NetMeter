package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import java.time.Instant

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

    /**
     * The alert center's counts: active findings by classification, and marked findings. V0.9 step 8 (OD-096):
     * [newSinceLastVisit], the active app findings first seen after the last visit (0 with no last visit recorded).
     */
    data class Counts(
        val reviewRecommended: Int,
        val forYourInformation: Int,
        val marked: Int,
        val newSinceLastVisit: Int = 0,
    ) : SecurityAlertsCardSummary

    /** One summary text with its count (null for a text without one). */
    data class Part(@param:StringRes val text: Int, val count: Int? = null)

    companion object {
        /**
         * V0.7 step 11c: a scan that couldn't read every app and counted nothing is [NotChecked], never "No findings
         * from NetMeter's checks".
         */
        fun of(alerts: SecurityAlerts?, lastVisit: Instant? = null): SecurityAlertsCardSummary {
            if (alerts == null || !alerts.appsChecked) return NotChecked
            val counts = Counts(
                reviewRecommended = alerts.reviewRecommended,
                forYourInformation = alerts.forYourInformation,
                marked = alerts.reviewed + alerts.dismissed,
                newSinceLastVisit = alerts.newSince(lastVisit).size,
            )
            val nothingCounted = counts.reviewRecommended + counts.forYourInformation + counts.marked == 0
            return if (nothingCounted && alerts.incompleteApps > 0) NotChecked else counts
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
            // V0.9 step 8 (OD-096): first, and only when something is new (owner decision).
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_new, newSinceLastVisit)
                .takeIf { newSinceLastVisit > 0 },
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_review, reviewRecommended)
                .takeIf { reviewRecommended > 0 },
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_info, forYourInformation)
                .takeIf { forYourInformation > 0 },
            SecurityAlertsCardSummary.Part(R.string.feature_dashboard_security_alerts_marked, marked)
                .takeIf { marked > 0 },
        )
    }
}

/**
 * V0.96 UX-08 (OD-109 B): the one line the card shows: the most important count after "New since your last visit",
 * which the dashboard's top line shows (UX-07); TalkBack still reads every line ([parts]).
 */
internal fun SecurityAlertsCardSummary.visibleParts(): List<SecurityAlertsCardSummary.Part> =
    parts().filter { it.text != R.string.feature_dashboard_security_alerts_new }.take(1)
