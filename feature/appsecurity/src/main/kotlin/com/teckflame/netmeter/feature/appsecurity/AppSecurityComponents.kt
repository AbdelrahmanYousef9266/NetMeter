package com.teckflame.netmeter.feature.appsecurity

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
internal val MaxContentWidth = 840.dp
internal val MinTouchTarget = 48.dp
private val IconSize = 40.dp

/** Test tags. Public so `:app` instrumented tests can find the nodes. */
object AppSecurityTestTags {
    const val LIST: String = "appSecurityList"
    const val APP_DETAIL: String = "appSecurityAppDetail"
    const val FINDING_DETAIL: String = "appSecurityFindingDetail"
    const val LIMITS: String = "appSecurityLimits"

    /** V0.9 step 8: the app detail's learning line. */
    const val LEARNING: String = "appSecurityLearning"

    /** V0.9 step 9: "No findings from NetMeter's other checks." under the learning line. */
    const val LEARNING_NO_OTHER_FINDINGS: String = "appSecurityLearningNoOtherFindings"
}

/** Display-only lookups, by package name (OD-042 rows 2 and 20); tests pass lambdas that return fixed values. */
internal data class DisplayLookups(
    val label: suspend (packageName: String) -> String?,
    val icon: suspend (packageName: String, sizePx: Int) -> ImageBitmap?,
    val version: suspend (packageName: String) -> String?,
) {
    companion object {
        val None = DisplayLookups({ null }, { _, _ -> null }, { null })
    }
}

/** The app's name: its package name until the name is loaded, and if Android no longer has it. */
@Composable
internal fun appName(packageName: String, display: DisplayLookups): String {
    val name by produceState(initialValue = packageName, packageName) {
        value = display.label(packageName) ?: packageName
    }
    return name
}

/** The app's icon, or the generic app icon. Decorative: the name next to it says which app it is. */
@Composable
internal fun AppIcon(packageName: String, display: DisplayLookups, modifier: Modifier = Modifier) {
    val sizePx = with(LocalDensity.current) { IconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx) {
        value = display.icon(packageName, sizePx)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier.size(IconSize))
    } else {
        Icon(
            painter = painterResource(NetMeterIcons.App),
            contentDescription = null,
            modifier = modifier
                .size(IconSize)
                .padding(8.dp),
        )
    }
}

@Composable
internal fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

/** "Checking your apps…" with a progress bar, above the last result while a new scan runs (RISK-050). */
@Composable
internal fun CheckingBanner(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = stringResource(R.string.feature_appsecurity_checking), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

/** "Couldn't check your apps." with "Try again" (the error state, and above an earlier result). */
@Composable
internal fun CheckFailed(onTryAgain: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.feature_appsecurity_error),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onTryAgain) { Text(text = stringResource(R.string.feature_appsecurity_try_again)) }
    }
}
