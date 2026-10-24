package com.teckflame.netmeter.feature.dashboard

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus

/**
 * The App Security card's summary (UI-SCR-001 V0.5, FR-DASH-005), from the **last scan of this process** only: the
 * dashboard never starts a scan (OD-047); App Security and Privacy Monitor scan while they are visible. Counts
 * match App Security's list sections: [reviewRecommended] and [forYourInformation] count apps by their most serious
 * unmarked finding; [marked] counts findings marked reviewed or dismissed.
 */
sealed interface AppSecurityCardSummary {
    /** No scan in this process yet: "Check the access your apps have". */
    data object NotChecked : AppSecurityCardSummary

    data class Counts(val reviewRecommended: Int, val forYourInformation: Int, val marked: Int) :
        AppSecurityCardSummary

    /** One summary text with its count (null for a text without one). */
    data class Part(@param:StringRes val text: Int, val count: Int? = null)

    companion object {
        /**
         * V0.7 step 11c: a scan that couldn't read every app and counted nothing is [NotChecked] ("Check the access
         * your apps have"), never "No findings from NetMeter's checks".
         */
        fun of(scan: AppScan?): AppSecurityCardSummary {
            if (scan == null) return NotChecked
            val counts = Counts(
                reviewRecommended = scan.apps.count { it.highestActive == Classification.SUSPICIOUS },
                forYourInformation = scan.apps.count { it.highestActive == Classification.INFORMATIONAL },
                marked = scan.apps.sumOf { app ->
                    app.findings.count { it.status == FindingStatus.REVIEWED || it.status == FindingStatus.DISMISSED }
                },
            )
            val nothingCounted = counts.reviewRecommended + counts.forYourInformation + counts.marked == 0
            return if (nothingCounted && scan.incompleteApps > 0) NotChecked else counts
        }
    }
}

/**
 * The card's lines: "Review recommended ({n})" **only** when an R-01 finding is active, "For your information
 * ({n})", "Reviewed or dismissed ({n})", or "No findings from NetLucid's checks" when the scan found nothing.
 * Counts only, no colour, no warning words. V0.96 UX-08 (OD-109 B): the card shows the first line only, as plain
 * text ([visibleParts]); TalkBack still reads them all.
 */
internal fun AppSecurityCardSummary.parts(): List<AppSecurityCardSummary.Part> = when (this) {
    AppSecurityCardSummary.NotChecked ->
        listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_not_checked))

    is AppSecurityCardSummary.Counts -> if (reviewRecommended + forYourInformation + marked == 0) {
        listOf(AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_no_findings))
    } else {
        listOfNotNull(
            AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_review, reviewRecommended)
                .takeIf { reviewRecommended > 0 },
            AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_info, forYourInformation)
                .takeIf { forYourInformation > 0 },
            AppSecurityCardSummary.Part(R.string.feature_dashboard_app_security_marked, marked).takeIf { marked > 0 },
        )
    }
}

/** V0.96 UX-08 (OD-109 B): the one line the card shows, the most important count ([parts]' first line). */
internal fun AppSecurityCardSummary.visibleParts(): List<AppSecurityCardSummary.Part> = parts().take(1)
