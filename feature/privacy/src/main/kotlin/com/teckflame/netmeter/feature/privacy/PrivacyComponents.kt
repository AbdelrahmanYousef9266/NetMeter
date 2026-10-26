package com.teckflame.netmeter.feature.privacy

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.CheckPhase
import com.teckflame.netmeter.core.designsystem.component.CheckStatus
import com.teckflame.netmeter.core.designsystem.component.CheckTexts
import com.teckflame.netmeter.core.designsystem.component.TopBarAction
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
    // V0.96 UX-14: the one top-bar pattern (icon, label for TalkBack and as a tooltip, 48 dp).
    TopBarAction(
        icon = NetMeterIcons.Refresh,
        label = stringResource(R.string.feature_privacy_check_again),
        onClick = onCheckAgain,
    )
}

/** The check's phase: running (no result yet, or a new scan above the last result), failed, or finished. */
internal fun ScanContent<*>.checkPhase(): CheckPhase = when (this) {
    ScanContent.Loading -> CheckPhase.CHECKING

    ScanContent.Error -> CheckPhase.FAILED

    is ScanContent.Result -> when {
        progress.checking -> CheckPhase.CHECKING
        progress.failed -> CheckPhase.FAILED
        else -> CheckPhase.FINISHED
    }
}

/**
 * "Checking your apps…" with a progress bar (before the first result, and above the last result while a new scan
 * runs, RISK-050), "Couldn't check your apps." with "Try again", or "Checked {time}": one polite live region for
 * TalkBack (V0.95 step 5).
 */
@Composable
internal fun ScanStatus(content: ScanContent<*>, onTryAgain: () -> Unit) {
    CheckStatus(
        phase = content.checkPhase(),
        texts = CheckTexts(
            checking = stringResource(R.string.feature_privacy_checking),
            failed = stringResource(R.string.feature_privacy_error),
            tryAgain = stringResource(R.string.feature_privacy_try_again),
        ),
        onTryAgain = onTryAgain,
    )
}
