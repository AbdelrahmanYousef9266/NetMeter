package com.teckflame.netmeter.feature.traffic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.component.LabeledValueRow
import com.teckflame.netmeter.core.designsystem.component.PrimaryButton
import com.teckflame.netmeter.core.designsystem.format.DataFormat
import com.teckflame.netmeter.core.designsystem.format.spokenText
import com.teckflame.netmeter.core.designsystem.format.text
import com.teckflame.netmeter.core.domain.model.traffic.ByteRate

/** Maximum content width on large screens (UI/UX Specification, window sizes). */
internal val MaxContentWidth = 840.dp

/** Test tags of the traffic screens. Public so `:app` instrumented tests can find their nodes. */
object TrafficTestTags {
    const val LIST: String = "trafficList"
    const val APP_USAGE_LIST: String = "appUsageList"
    const val HISTORY_LIST: String = "usageHistoryList"
    const val RATIONALE: String = "usageAccessRationale"
    const val CONTINUE: String = "usageAccessContinue"
    const val NOT_NOW: String = "usageAccessNotNow"
}

/** A text and what TalkBack reads for it, when they differ (units are spoken in words). */
internal data class Spoken(val text: String, val spoken: String = text)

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

/** One labelled value in a card (V0.96 UX-16). TalkBack reads it as one item: "label, value" with units in words. */
@Composable
internal fun LabelValueRow(label: String, value: Spoken, modifier: Modifier = Modifier) {
    LabeledValueRow(label = label, values = listOf(value.text), spokenValue = value.spoken, modifier = modifier)
}

/**
 * V0.96 UX-16: one of the "Now" rates (download, upload) as a large number under its label. TalkBack reads it as one
 * item: "label, value" with units in words.
 */
@Composable
internal fun LargeRate(label: String, value: Spoken, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = "$label, ${value.spoken}" },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value.text, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
internal fun LoadingContent() {
    val loadingDescription = stringResource(R.string.feature_traffic_loading)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = loadingDescription })
    }
}

/** A message with "Try again". */
@Composable
internal fun ErrorWithRetry(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(stringResource(R.string.feature_traffic_try_again), onClick = onRetry)
    }
}

/** A single rate, for example "1.2 MB/s", spoken "1.2 megabytes per second". */
@Composable
internal fun rateText(bytesPerSecond: Double): Spoken =
    DataFormat.rate(bytesPerSecond).let { Spoken(it.text(), it.spokenText()) }

/** A usage amount, for example "245 MB", spoken "245 megabytes". */
@Composable
internal fun usageText(bytes: Long): Spoken = DataFormat.usage(bytes).let { Spoken(it.text(), it.spokenText()) }

/** "↓ 0.4 kB/s · ↑ 0.1 kB/s", spoken "download 0.4 kilobytes per second, upload 0.1 kilobytes per second". */
@Composable
internal fun ratePairText(rate: ByteRate): Spoken {
    val down = rateText(rate.downloadBytesPerSecond)
    val up = rateText(rate.uploadBytesPerSecond)
    return Spoken(
        stringResource(R.string.feature_traffic_rate_pair, down.text, up.text),
        stringResource(R.string.feature_traffic_rate_pair_spoken, down.spoken, up.spoken),
    )
}

@Composable
internal fun FullScreenMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
