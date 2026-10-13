package com.teckflame.netmeter.core.findingui.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
    val label = classification.labelRes() ?: return
    val colors = MaterialTheme.colorScheme
    val (container, content) = if (classification == Classification.SUSPICIOUS) {
        colors.tertiaryContainer to colors.onTertiaryContainer
    } else {
        colors.surfaceVariant to colors.onSurfaceVariant
    }
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
