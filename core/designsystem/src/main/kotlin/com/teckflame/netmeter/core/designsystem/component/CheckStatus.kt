package com.teckflame.netmeter.core.designsystem.component

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.R
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import java.util.Date

/** Test tag of [CheckStatus]'s text, for the screens' tests. */
const val CHECK_STATUS_TAG: String = "checkStatus"

/** [CheckStatus]'s saved finish time while the check isn't finished. */
private const val NOT_FINISHED = 0L

/** Where a screen's check stands. */
enum class CheckPhase { CHECKING, FAILED, FINISHED }

/** A screen's own words for [CheckStatus]: "Checking your apps…", "Couldn't check your apps.", and "Try again". */
data class CheckTexts(val checking: String, val failed: String, val tryAgain: String)

/**
 * The status of a screen's check (V0.95 step 5, NFR-A11Y-001, WCAG 4.1.3): while it runs, the screen's checking text
 * with a progress bar; when it fails, the failure text with "Try again"; when it has finished, "Checked {time}"
 * (V0.96 UX-09, L-05), the time the check finished in the device's time format.
 * One text, kept from the first frame of the screen, is a polite live region, so TalkBack announces each change once
 * (a check starting, finishing, or failing) and nothing while the check runs: the progress bar is indeterminate and
 * says nothing. Placed where the screens showed "Checking…" and "Couldn't check…" before.
 *
 * The finish time is taken when this status first shows [CheckPhase.FINISHED] after another phase (or on the
 * screen's first frame), and kept across configuration changes; nothing is stored. [now] is for tests.
 */
@Composable
fun CheckStatus(
    phase: CheckPhase,
    texts: CheckTexts,
    onTryAgain: () -> Unit,
    modifier: Modifier = Modifier,
    now: () -> Long = System::currentTimeMillis,
) {
    // Taken again each time the phase becomes FINISHED; restored, not re-taken, after a configuration change.
    val finished = phase == CheckPhase.FINISHED
    val finishedAt: Long = rememberSaveable(finished) { if (finished) now() else NOT_FINISHED }
    val context = LocalContext.current
    val time = if (finished) DateFormat.getTimeFormat(context).format(Date(finishedAt)) else ""
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when (phase) {
                    CheckPhase.CHECKING -> texts.checking
                    CheckPhase.FAILED -> texts.failed
                    CheckPhase.FINISHED -> stringResource(R.string.core_designsystem_checked_at, time)
                },
                style = when (phase) {
                    CheckPhase.FAILED -> MaterialTheme.typography.bodyLarge
                    CheckPhase.CHECKING -> MaterialTheme.typography.bodyMedium
                    CheckPhase.FINISHED -> MaterialTheme.typography.bodySmall
                },
                color = if (phase == CheckPhase.FINISHED) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color.Unspecified
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag(CHECK_STATUS_TAG)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (phase == CheckPhase.FAILED) PrimaryButton(texts.tryAgain, onClick = onTryAgain)
        }
        if (phase == CheckPhase.CHECKING) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Preview
@Composable
private fun CheckStatusPreview() {
    NetMeterTheme {
        CheckStatus(
            phase = CheckPhase.FAILED,
            texts = CheckTexts("Checking your apps…", "Couldn't check your apps.", "Try again"),
            onTryAgain = {},
        )
    }
}
