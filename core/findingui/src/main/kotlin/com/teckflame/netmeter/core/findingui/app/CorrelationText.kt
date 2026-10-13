package com.teckflame.netmeter.core.findingui.app

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.correlation.CorrelationStatus
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.findingui.R

/*
 * Correlation texts (C-01, C-02; V0.7 step 10, plan §3): the summaries and "what changed" with T as "5 MB" and the
 * counting days, the evidence level in words, and why the rules emitted nothing (plan §3.4). Keys only come from the
 * rules (`CorrelationRules` in `:core:detection`); gate 14 reads this file's literals too.
 */

/** C-01's summary and C-02's by capability (V0.7 step 10): the keys of `CorrelationRules` in `:core:detection`. */
internal val CORRELATION_SUMMARIES = mapOf(
    "corr_c01_summary" to R.string.core_findingui_c01_summary,
    "corr_c02_summary_microphone" to R.string.core_findingui_c02_summary_microphone,
    "corr_c02_summary_camera" to R.string.core_findingui_c02_summary_camera,
    "corr_c02_summary_both" to R.string.core_findingui_c02_summary_both,
)

/**
 * C-02's "why" by capability (V0.7 step 12b, owner decision: the text names the microphone, the camera, or both). The
 * rule's why key has no capability argument, and the rule outputs stay unchanged (`correlation-outputs.txt`), so the
 * capability is taken from the same finding's summary key, which names it.
 */
internal val C02_WHYS = mapOf(
    "corr_c02_summary_microphone" to R.string.core_findingui_c02_why_microphone,
    "corr_c02_summary_camera" to R.string.core_findingui_c02_why_camera,
    "corr_c02_summary_both" to R.string.core_findingui_c02_why_both,
)

/**
 * A correlation text: the app, T in MB as text (`thresholdBytes` 5000000 is "5"), and the counting days; null if an
 * argument is missing or not a number. Never a byte value per day (the rules give none).
 */
internal fun correlationText(@StringRes id: Int, key: TextKey): UiText? {
    val megabytes = key.arg("thresholdBytes")?.toBigDecimalOrNull()?.movePointLeft(MB_DIGITS)?.stripTrailingZeros()
    val days = key.arg("days")?.toIntOrNull()
    return if (megabytes == null || days == null) {
        null
    } else {
        res(id, TextArg.AppName, TextArg.Plain(megabytes.toPlainString()), TextArg.Plain("$days"))
    }
}

/** 1 MB = 1,000,000 bytes (OD-025, OD-077). */
private const val MB_DIGITS = 6

/** What changed when the finding was escalated (invariant 8; V0.7 C-01), or null when nothing was escalated. */
fun Finding.whatChangedText(): UiText? = explanation.whatChanged?.let { changed ->
    when (changed.key) {
        "corr_c01_what_changed" -> correlationText(R.string.core_findingui_c01_what_changed, changed)
        else -> null
    }
}

/** The evidence level in words for the detail, or null for a level the app shows no sentence for. */
@StringRes
fun EvidenceLevel.descriptionRes(): Int? = when (this) {
    EvidenceLevel.CAPABILITY -> R.string.feature_appsecurity_evidence_level_capability
    EvidenceLevel.SUSPICIOUS_CORRELATION -> R.string.core_findingui_evidence_level_correlation
    EvidenceLevel.OBSERVED_BEHAVIOR, EvidenceLevel.MALICIOUS_EVIDENCE -> null
}

/**
 * Why the correlation rules emitted nothing (plan §3.4, V0.7 step 10), for the screens to say; null when they ran
 * ([CorrelationStatus.CHECKED]). Never "nothing found" for a status that is not [CorrelationStatus.CHECKED].
 */
fun CorrelationStatus.statusText(storedDays: Int): UiText? = when (this) {
    CorrelationStatus.NO_USAGE_ACCESS -> res(R.string.core_findingui_status_no_usage_access)

    CorrelationStatus.NO_HISTORY, CorrelationStatus.NOT_ENOUGH_HISTORY -> res(
        R.string.core_findingui_status_not_enough_history,
        TextArg.Plural(UiPlural(R.plurals.core_findingui_days_so_far, storedDays)),
    )

    CorrelationStatus.HISTORY_UNREADABLE -> res(R.string.core_findingui_status_unreadable)

    CorrelationStatus.CHECKED -> null
}
