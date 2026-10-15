package com.teckflame.netmeter.feature.privacy

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
object PrivacyTestTags {
    const val LIST: String = "privacyList"
    const val APPS: String = "privacyCapabilityApps"
    const val LIMITS: String = "privacyLimits"

    /** V0.7 step 10: why NetMeter did not compare access with data use (plan §3.4). */
    const val CORRELATION_STATUS: String = "privacyCorrelationStatus"
    const val LEARNING_STATUS: String = "privacyLearningStatus"

    fun row(key: String): String = "privacyRow:$key"
}

/** Display-only lookups by package name; tests pass lambdas with fixed values. */
internal data class PrivacyLookups(
    val label: suspend (packageName: String) -> String?,
    val icon: suspend (packageName: String, sizePx: Int) -> ImageBitmap?,
) {
    companion object {
        val None = PrivacyLookups({ null }, { _, _ -> null })
    }
}

/** The app's name: its package name until the name is loaded, and if Android no longer has it. */
@Composable
internal fun appName(packageName: String, lookups: PrivacyLookups): String {
    val name by produceState(initialValue = packageName, packageName) {
        value = lookups.label(packageName) ?: packageName
    }
    return name
}

/** The app's icon, or the generic app icon; decorative (the name says which app it is). */
@Composable
internal fun AppIcon(packageName: String, lookups: PrivacyLookups) {
    val sizePx = with(LocalDensity.current) { IconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx) {
        value = lookups.icon(packageName, sizePx)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(IconSize))
    } else {
        Icon(
            painter = painterResource(NetMeterIcons.App),
            contentDescription = null,
            modifier = Modifier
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

/** "Check again" (refresh icon, at least 48 × 48 dp). */
@Composable
internal fun CheckAgainButton(onCheckAgain: () -> Unit) {
    IconButton(onClick = onCheckAgain) {
        Icon(
            painter = painterResource(NetMeterIcons.Refresh),
            contentDescription = stringResource(R.string.feature_privacy_check_again),
        )
    }
}

/** "Checking your apps…" with a progress indicator, before the first result of this process. */
@Composable
internal fun Loading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(text = stringResource(R.string.feature_privacy_checking), style = MaterialTheme.typography.bodyLarge)
    }
}

/** "Checking your apps…" with a progress bar, above the last result while a new scan runs (RISK-050). */
@Composable
internal fun CheckingBanner() {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = stringResource(R.string.feature_privacy_checking), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

/** "Couldn't check your apps." with "Try again". */
@Composable
internal fun CheckFailed(onTryAgain: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.feature_privacy_error),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onTryAgain) { Text(text = stringResource(R.string.feature_privacy_try_again)) }
    }
}
