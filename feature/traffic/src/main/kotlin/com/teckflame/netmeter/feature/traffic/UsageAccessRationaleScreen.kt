package com.teckflame.netmeter.feature.traffic

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.InlineTextButton
import com.teckflame.netmeter.core.designsystem.component.NetMeterTopAppBar
import com.teckflame.netmeter.core.designsystem.component.PrimaryButton
import com.teckflame.netmeter.core.designsystem.component.SecondaryButton
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** Font scale from which the two buttons are stacked full width instead of side by side (UI-SCR-011). */
private const val STACK_BUTTONS_FONT_SCALE = 1.5f

/**
 * Stateless Usage Access rationale (UI-SCR-011, FR-APP-006, FR-TRAFFIC-005, NFR-PERM-003): what is requested, why,
 * what is and isn't read, what is stored, that nothing leaves the device, and how to turn it off. "Continue" and
 * "Not now" have equal visual weight (same style, same width). Declining is a first-class choice.
 *
 * [showRestrictedHelp] adds, at the top, the "Couldn't turn on Usage Access?" help with "Open App info". It is shown
 * only after a failed attempt (see UsageAccessRationaleUiState), never by default.
 */
@Composable
internal fun UsageAccessRationaleScreen(
    showRestrictedHelp: Boolean,
    onNavigateUp: () -> Unit,
    onContinue: () -> Unit,
    onNotNow: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            NetMeterTopAppBar(
                title = stringResource(R.string.feature_traffic_rationale_title),
                onNavigateUp = onNavigateUp,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag(TrafficTestTags.RATIONALE),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (showRestrictedHelp) RestrictedHelp(onOpenAppInfo)
                Part(R.string.feature_traffic_rationale_will_read_heading, R.string.feature_traffic_rationale_will_read)
                Part(R.string.feature_traffic_rationale_wont_read_heading, R.string.feature_traffic_rationale_wont_read)
                Part(R.string.feature_traffic_rationale_stored_heading, R.string.feature_traffic_rationale_stored)
                Part(R.string.feature_traffic_rationale_goes_heading, R.string.feature_traffic_rationale_goes)
                Part(R.string.feature_traffic_rationale_turn_off_heading, R.string.feature_traffic_rationale_turn_off)
                Choice(onContinue = onContinue, onNotNow = onNotNow)
            }
        }
    }
}

/** Shown only after a failed attempt: calm and factual, with the way to App info. */
@Composable
private fun RestrictedHelp(onOpenAppInfo: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Part(R.string.feature_traffic_rationale_restricted_heading, R.string.feature_traffic_rationale_restricted)
        InlineTextButton(stringResource(R.string.feature_traffic_rationale_open_app_info), onClick = onOpenAppInfo)
    }
}

@Composable
private fun Part(@StringRes heading: Int, @StringRes body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionHeading(stringResource(heading))
        Text(text = stringResource(body), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * "Continue" and "Not now": the same width and height, side by side or stacked at a large font scale. V0.96 UX-13:
 * "Continue" is the screen's main step (filled), "Not now" outlined; declining stays a first-class choice (Design
 * Principles 5 and 10, NFR-PERM-003): the same size, always visible.
 */
@Composable
private fun Choice(onContinue: () -> Unit, onNotNow: () -> Unit) {
    val stacked = LocalDensity.current.fontScale >= STACK_BUTTONS_FONT_SCALE
    val continueButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        PrimaryButton(
            stringResource(R.string.feature_traffic_rationale_continue),
            onClick = onContinue,
            modifier = buttonModifier.testTag(TrafficTestTags.CONTINUE),
        )
    }
    val notNowButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        SecondaryButton(
            stringResource(R.string.feature_traffic_rationale_not_now),
            onClick = onNotNow,
            modifier = buttonModifier.testTag(TrafficTestTags.NOT_NOW),
        )
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            notNowButton(Modifier.fillMaxWidth().heightIn(min = 48.dp))
            continueButton(Modifier.fillMaxWidth().heightIn(min = 48.dp))
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            notNowButton(Modifier.weight(1f).heightIn(min = 48.dp))
            continueButton(Modifier.weight(1f).heightIn(min = 48.dp))
        }
    }
}

@Preview
@Composable
private fun UsageAccessRationaleScreenPreview() {
    NetMeterTheme {
        UsageAccessRationaleScreen(
            showRestrictedHelp = false,
            onNavigateUp = {},
            onContinue = {},
            onNotNow = {},
            onOpenAppInfo = {},
        )
    }
}
