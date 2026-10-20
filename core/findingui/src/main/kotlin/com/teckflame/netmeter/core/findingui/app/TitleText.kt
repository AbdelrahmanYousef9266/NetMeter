package com.teckflame.netmeter.core.findingui.app

import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.findingui.R

/*
 * V0.95 step 8 (OD-078, OD-103; docs/05-design/v0.95-language-review.md, approved by the owner on 2026-10-19): the
 * title of an app finding, shown on its row (app name, "New", title, label, summary) and as its detail's first line, a
 * heading. Chosen by the finding's summary key, so a title always matches the summary next to it: an R-02 escalated by
 * C-01 carries C-01's summary key and so shows C-01's title. Pure function; the JVM golden record covers every key.
 */

/** The finding's title, or null for a key this module has no title for. */
fun Finding.titleText(): UiText? {
    val summary = explanation.summary
    val id = if (summary.key == R09_SUMMARY) {
        R09_TITLES[summary.arg("value")] ?: R09_OTHER_TITLE
    } else {
        TITLES[summary.key]
    }
    return id?.let { res(it) }
}

/** The key the golden record files a title under: the summary key, and R-09's kind (each kind has its own title). */
fun Finding.titleKey(): String {
    val summary = explanation.summary
    return if (summary.key == R09_SUMMARY) "${summary.key}{value=${summary.arg("value")}}" else summary.key
}

private const val R09_SUMMARY = "appsec_r09_summary"

private val TITLES = mapOf(
    "appsec_r01_summary" to R.string.core_findingui_r01_title,
    "appsec_r02_summary" to R.string.core_findingui_r02_title,
    "appsec_r03_summary" to R.string.core_findingui_r03_title,
    "appsec_r04_summary" to R.string.core_findingui_r04_title,
    "appsec_r05_summary" to R.string.core_findingui_r05_title,
    "appsec_r06_summary" to R.string.core_findingui_r06_title,
    "appsec_r07_summary" to R.string.core_findingui_r07_title,
    "appsec_r08_summary" to R.string.core_findingui_r08_title,
    "corr_c01_summary" to R.string.core_findingui_c01_title,
    "corr_c02_summary_microphone" to R.string.core_findingui_c02_title_microphone,
    "corr_c02_summary_camera" to R.string.core_findingui_c02_title_camera,
    "corr_c02_summary_both" to R.string.core_findingui_c02_title_both,
    "base_b01_summary" to R.string.core_findingui_b01_title,
)

/** R-09's title by `isMonitoringTool` value, as [monitoringKind] (anything else is "monitoring"). */
private val R09_TITLES = mapOf(
    "child_monitoring" to R.string.core_findingui_r09_title_parental,
    "enterprise_management" to R.string.core_findingui_r09_title_employee,
)
private val R09_OTHER_TITLE = R.string.core_findingui_r09_title_monitoring
