package com.teckflame.netmeter.core.findingui.app

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.findingui.R

/*
 * Explanation keys to words (V0.5 Plan §3 item 2, FR-DETECT-007): the domain holds keys and values only; every word
 * the user reads is a string resource of this module. Pure functions, so the JVM test can check that every rule
 * output has a string (TC-V05-005). Gate 14 reads this file's literals too (they are keys and values, not text).
 * Moved from `:feature:appsecurity` in V0.7 step 10 (OD-074) with identical text; the C-01/C-02 keys were added then.
 */

/** A string resource with its arguments, resolved on screen by [resolve]. */
data class UiText(@param:StringRes val id: Int, val args: List<TextArg> = emptyList())

/** A plural resource with its count. */
data class UiPlural(@param:PluralsRes val id: Int, val count: Int)

/** One argument of a [UiText]. */
sealed interface TextArg {
    /** The name of the app the text is about, looked up at display time. */
    data object AppName : TextArg

    /** The name of the app's installer (an app NetMeter can see), looked up at display time. */
    data object InstallerName : TextArg

    data class Text(val text: UiText) : TextArg

    data class Plain(val value: String) : TextArg

    /** A plural phrase with its count, such as "2 days so far" (V0.7 step 12b). */
    data class Plural(val plural: UiPlural) : TextArg
}

fun res(@StringRes id: Int, vararg args: TextArg) = UiText(id, args.toList())

internal fun TextKey.arg(name: String): String? = args[name]

/** The label of a classification, or null: High Risk and Confirmed Threat have no text (FR-DETECT-008, OD-043). */
@StringRes
fun Classification.labelRes(): Int? = when (this) {
    Classification.INFORMATIONAL -> R.string.feature_appsecurity_label_informational
    Classification.SUSPICIOUS -> R.string.feature_appsecurity_label_suspicious
    Classification.NORMAL, Classification.HIGH_RISK, Classification.CONFIRMED_THREAT -> null
}

/** The finding's one-paragraph summary (plan §4.2), or null for a key this module has no words for. */
fun Finding.summaryText(app: ScannedApp): UiText? {
    val summary = explanation.summary
    return when (summary.key) {
        "appsec_r01_summary" -> R01_SUMMARIES[summary.arg("with")]?.let { res(it, TextArg.AppName) }

        "appsec_r02_summary" -> res(R.string.feature_appsecurity_r02_summary, TextArg.AppName)

        "appsec_r03_summary" ->
            res(R.string.feature_appsecurity_r03_summary, TextArg.AppName, TextArg.Text(app.installSourceText()))

        "appsec_r04_summary" -> res(R.string.feature_appsecurity_r04_summary, TextArg.AppName)

        "appsec_r05_summary" -> res(R.string.feature_appsecurity_r05_summary, TextArg.AppName)

        "appsec_r06_summary" -> summary.arg("targetSdk")?.toIntOrNull()?.let { olderAndroid(it) }

        "appsec_r07_summary" -> res(R.string.feature_appsecurity_r07_summary, TextArg.AppName)

        "appsec_r08_summary" -> res(R.string.feature_appsecurity_r08_summary, TextArg.AppName)

        "appsec_r09_summary" -> res(
            R.string.feature_appsecurity_r09_summary,
            TextArg.AppName,
            TextArg.Text(res(monitoringKind(summary.arg("value")))),
        )

        else -> OTHER_SUMMARIES[summary.key]?.invoke(summary)
    }
}

/**
 * The summaries of the V0.7 correlation rules and, since V0.9 step 8, B-01's (unusual for this app; no number: the
 * finding holds none), by key.
 */
private val OTHER_SUMMARIES: Map<String, (TextKey) -> UiText?> =
    CORRELATION_SUMMARIES.mapValues { (_, id) -> { key: TextKey -> correlationText(id, key) } } +
        ("base_b01_summary" to { _: TextKey -> res(R.string.core_findingui_b01_summary, TextArg.AppName) })

/** R-01's summary by what comes with accessibility (the rule's "with" value). */
private val R01_SUMMARIES = mapOf(
    "notification_access" to R.string.feature_appsecurity_r01_summary_notifications,
    "device_admin" to R.string.feature_appsecurity_r01_summary_device_admin,
    "both" to R.string.feature_appsecurity_r01_summary_both,
)

private fun olderAndroid(targetSdk: Int): UiText {
    val version = ANDROID_VERSIONS[targetSdk]
    return if (version != null) {
        res(R.string.feature_appsecurity_r06_summary, TextArg.AppName, TextArg.Plain(version))
    } else {
        res(R.string.feature_appsecurity_r06_summary_api, TextArg.AppName, TextArg.Plain("$targetSdk"))
    }
}

/**
 * Android version names of the API levels R-06 can report (below 23 since OD-055); older levels are shown as API
 * levels.
 */
private val ANDROID_VERSIONS = mapOf(
    22 to "5.1",
    21 to "5.0",
)

/** `isMonitoringTool` values (Play's documented values; anything else is "monitoring"). */
@StringRes
fun monitoringKind(value: String?): Int = when (value) {
    "child_monitoring" -> R.string.feature_appsecurity_r09_parental
    "enterprise_management" -> R.string.feature_appsecurity_r09_employee
    else -> R.string.feature_appsecurity_r09_monitoring
}

/** Why the finding has its classification, or null for an unknown key. */
fun Finding.whyText(): UiText? = when (explanation.whyClassified.key) {
    "appsec_why_capability" -> res(R.string.feature_appsecurity_why_capability, TextArg.AppName)
    "appsec_why_capability_combination" -> res(R.string.feature_appsecurity_why_combination, TextArg.AppName)
    "corr_c01_why" -> res(R.string.core_findingui_c01_why, TextArg.AppName)
    "corr_c02_why" -> C02_WHYS[explanation.summary.key]?.let { res(it, TextArg.AppName) }
    "base_b01_why" -> res(R.string.core_findingui_b01_why, TextArg.AppName)
    else -> null
}

/** What the evidence does not show (required below Confirmed Threat, invariant 5), or null for an unknown key. */
fun Finding.doesNotProveText(): UiText? = when (explanation.whatThisDoesNotProve?.key) {
    "appsec_does_not_prove" -> res(R.string.feature_appsecurity_does_not_prove, TextArg.AppName)
    "corr_c01_does_not_prove" -> res(R.string.core_findingui_c01_does_not_prove, TextArg.AppName)
    "corr_c02_does_not_prove" -> res(R.string.core_findingui_c02_does_not_prove, TextArg.AppName)
    "base_b01_does_not_prove" -> res(R.string.core_findingui_b01_does_not_prove, TextArg.AppName)
    else -> null
}

/** Rules whose findings show the safety note (plan §5): R-01 and R-09. */
val Finding.showsSafetyNote: Boolean get() = ruleId == "R-01" || ruleId == "R-09"
