package com.teckflame.netmeter.feature.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.CheckPhase
import com.teckflame.netmeter.core.designsystem.component.CheckStatus
import com.teckflame.netmeter.core.designsystem.component.CheckTexts
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.findingui.app.AppFindingSummary
import com.teckflame.netmeter.core.findingui.network.InformationalLabel
import com.teckflame.netmeter.core.findingui.network.toItem

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
internal val MaxContentWidth = 840.dp

/** Minimum touch target (NFR-A11Y-004). */
internal val MinTouchTarget = 48.dp

/** Test tags. Public so `:app` instrumented tests can find the nodes. */
object AlertsTestTags {
    const val LIST: String = "alertsList"
    const val DETAIL: String = "alertsDetail"
    const val LIMITS: String = "alertsLimits"
    const val CORRELATION_STATUS: String = "alertsCorrelationStatus"
    const val EMPTY: String = "alertsEmpty"
    const val LEARNING_STATUS: String = "alertsLearningStatus"
    const val NEW_LABEL: String = "alertsNewLabel"

    /** One alert row, by finding id. */
    fun row(findingId: String): String = "alertsRow:$findingId"

    /** A section heading ("REVIEW_RECOMMENDED", …). */
    fun section(name: String): String = "alertsSection:$name"
}

/** The app's name: its package name until the name is loaded, and if Android no longer has it. */
@Composable
internal fun appName(packageName: String, label: suspend (String) -> String?): String {
    val name by produceState(initialValue = packageName, packageName) { value = label(packageName) ?: packageName }
    return name
}

/**
 * One alert row (plan §7.1): an app finding shows the app's name, the label as text, and the summary; a network
 * finding shows its title (as on Network Security), "The Wi-Fi network you're connected to", the label, and the
 * summary. Never a bare label (FR-ALERT-001). One button for TalkBack, read in that order.
 */
@Composable
internal fun AlertRow(alert: Alert, label: suspend (String) -> String?, isNew: Boolean = false, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 8.dp)
            .testTag(AlertsTestTags.row(alert.finding.id)),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (alert) {
            is Alert.AppAlert -> {
                val name = appName(alert.app.app.packageName, label)
                Text(text = name, style = MaterialTheme.typography.titleMedium)
                if (isNew) NewLabel()
                AppFindingSummary(alert.finding, alert.app, name)
            }

            is Alert.NetworkAlert -> alert.finding.toItem()?.let { item ->
                Text(text = stringResource(item.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.feature_alerts_network_subject),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InformationalLabel(item.label)
                Text(text = stringResource(item.summary), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * "New" (V0.9 step 8, OD-096): a word, never a dot or a colour alone, so TalkBack reads it with the row; the same
 * shape as the classification label.
 */
@Composable
internal fun NewLabel(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.testTag(AlertsTestTags.NEW_LABEL),
    ) {
        Text(
            text = stringResource(R.string.feature_alerts_new_label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** The checks' phase from whether a result exists and the [progress] of the checks. */
internal fun checkPhase(hasResult: Boolean, failedWithoutResult: Boolean, progress: CheckProgress?): CheckPhase = when {
    failedWithoutResult -> CheckPhase.FAILED
    !hasResult || progress?.checking == true -> CheckPhase.CHECKING
    progress?.failed == true -> CheckPhase.FAILED
    else -> CheckPhase.FINISHED
}

/**
 * "Checking your apps and network…" with a progress bar (before the first result, and above the last result while
 * new checks run), "Couldn't check your apps." with "Try again", or "Check finished.": one polite live region for
 * TalkBack (V0.95 step 5).
 */
@Composable
internal fun ChecksStatus(phase: CheckPhase, onTryAgain: () -> Unit, modifier: Modifier = Modifier) {
    CheckStatus(
        phase = phase,
        texts = CheckTexts(
            checking = stringResource(R.string.feature_alerts_checking),
            failed = stringResource(R.string.feature_alerts_error),
            tryAgain = stringResource(R.string.feature_alerts_try_again),
        ),
        onTryAgain = onTryAgain,
        modifier = modifier,
    )
}
