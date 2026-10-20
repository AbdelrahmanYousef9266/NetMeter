package com.teckflame.netmeter.feature.appsecurity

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
 * runs, RISK-050), "Couldn't check your apps." with "Try again", or "Check finished.": one polite live region for
 * TalkBack (V0.95 step 5).
 */
@Composable
internal fun ScanStatus(content: ScanContent<*>, onTryAgain: () -> Unit, modifier: Modifier = Modifier) {
    CheckStatus(
        phase = content.checkPhase(),
        texts = CheckTexts(
            checking = stringResource(R.string.feature_appsecurity_checking),
            failed = stringResource(R.string.feature_appsecurity_error),
            tryAgain = stringResource(R.string.feature_appsecurity_try_again),
        ),
        onTryAgain = onTryAgain,
        modifier = modifier,
    )
}
