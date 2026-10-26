package com.teckflame.netmeter.core.findingui.app

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.teckflame.netmeter.core.designsystem.component.Pill
import com.teckflame.netmeter.core.designsystem.component.PillTone
import com.teckflame.netmeter.core.designsystem.component.StatusPill
import com.teckflame.netmeter.core.domain.model.finding.Classification

/*
 * Shared finding composables (V0.7 step 10, OD-074; moved from `:feature:appsecurity` unchanged): a text key in
 * words and a classification label. No rule logic.
 */

/** A [UiText] in words. [appName] fills [TextArg.AppName]; [installerName] fills [TextArg.InstallerName]. */
@Composable
fun UiText.resolve(appName: String, installerName: String? = null): String {
    val values = args.map { arg ->
        when (arg) {
            TextArg.AppName -> appName
            TextArg.InstallerName -> installerName.orEmpty()
            is TextArg.Plain -> arg.value
            is TextArg.Text -> arg.text.resolve(appName, installerName)
            is TextArg.Plural -> arg.plural.resolve()
        }
    }
    return stringResource(id, *values.toTypedArray())
}

@Composable
fun UiPlural.resolve(): String = pluralStringResource(id, count, count)

/**
 * A classification as text in a tonal colour (OD-043): "Review recommended" in the tertiary tone, "For your
 * information" neutral; never red, never a warning icon. Classifications without text show nothing.
 */
@Composable
fun ClassificationLabel(classification: Classification, modifier: Modifier = Modifier) {
    classification.pill()?.let { Pill(it, modifier) }
}

/**
 * V0.96 UX-11: a classification as a [StatusPill] for a [com.teckflame.netmeter.core.designsystem.component.StatusPillRow]
 * (the same text and tones as [ClassificationLabel]), or null for a classification without text.
 */
@Composable
fun Classification.pill(): StatusPill? {
    val label = labelRes() ?: return null
    val tone = if (this == Classification.SUSPICIOUS) PillTone.REVIEW_RECOMMENDED else PillTone.FOR_YOUR_INFORMATION
    return StatusPill(stringResource(label), tone)
}
