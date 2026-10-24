package com.teckflame.netmeter.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teckflame.netmeter.core.designsystem.R
import com.teckflame.netmeter.core.designsystem.icon.NetMeterIcons
import com.teckflame.netmeter.core.designsystem.theme.BrandTeal
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme

/** [BrandMark]'s corner radius as a fraction of its size (a rounded square, like a launcher icon). */
private const val TILE_CORNER_FRACTION = 0.25f

/** Test tag of [HeaderCard]'s title. */
const val HEADER_CARD_TITLE_TAG: String = "headerCardTitle"

/** The size of [HeaderCard]'s icon (an app icon, an area icon, or [BrandMark]). */
val HeaderIconSize: Dp = 48.dp

/** [HeaderCard]'s filled main action (UX-10: reachable without scrolling). */
data class HeaderAction(val label: String, val onClick: () -> Unit)

/**
 * What a [HeaderCard] shows under its title, all optional: the [subtitle] lines, each its own text that wraps and is
 * never cut (for example the package name and the version of the app detail, or a version), the [pills] (UX-11), and
 * the main [action].
 */
data class HeaderDetails(
    val subtitle: List<String> = emptyList(),
    val pills: List<StatusPill> = emptyList(),
    val action: HeaderAction? = null,
)

/**
 * V0.96 UX-10, UX-12, UX-19: the header of a finding or alert detail (the app's icon, its full name, the pills, the
 * summary, "Open app info"), of the app detail, and of Settings and About (the app's mark, "NetLucid", the version).
 *
 * - The [title] is the full name, wrapping as needed and never truncated (the top bar keeps a short title, UX-12); it
 *   is a heading for TalkBack.
 * - [icon] is decorative (the title says what it is): a feature's app icon, [HeaderAreaIcon], or [BrandMark].
 * - TalkBack reads it in one order: title, the subtitle lines, pills, action. The action is a [PrimaryButton] (the
 *   screen's one filled button, UX-13), 48 dp.
 * - Colours (V0.96 step 5, owner's choice): `onSecondaryContainer` on `secondaryContainer` (C32), calmer than the
 *   bright `primaryContainer` of step 3; the filled action stays `primary` (C05; against the card C33); the pills keep
 *   their own (C07–C09).
 */
@Composable
fun HeaderCard(
    title: String,
    modifier: Modifier = Modifier,
    details: HeaderDetails = HeaderDetails(),
    icon: (@Composable () -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(modifier = Modifier.size(HeaderIconSize), contentAlignment = Alignment.Center) { icon() }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .testTag(HEADER_CARD_TITLE_TAG)
                            .semantics { heading() },
                    )
                    details.subtitle.forEach { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            StatusPillRow(details.pills)
            details.action?.let { PrimaryButton(it.label, onClick = it.onClick, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

/** An area's own icon in a [HeaderCard] (decorative). */
@Composable
fun HeaderAreaIcon(@DrawableRes icon: Int) {
    Icon(painter = painterResource(icon), contentDescription = null)
}

/**
 * The app's mark (UX-19): the "Graph N" glyph (`core_designsystem_brand_glyph`, the launcher foreground's paths) on a
 * rounded Lucid Teal tile, [BrandTeal] in light and dark (the white glyph 5.96:1 on it, C30). Drawn from a drawable,
 * not from the adaptive launcher icon, which Compose can't paint. Decorative.
 */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = HeaderIconSize) {
    Box(
        modifier = modifier
            .size(size)
            .background(BrandTeal, RoundedCornerShape(size * TILE_CORNER_FRACTION)),
    ) {
        Image(
            painter = painterResource(R.drawable.core_designsystem_brand_glyph),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HeaderCardPreview() {
    NetMeterTheme {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HeaderCard(
                title = "Example Reader",
                details = HeaderDetails(
                    subtitle = listOf("com.example.reader", "Version 2.4.1"),
                    pills = listOf(
                        StatusPill("New", PillTone.NEW),
                        StatusPill("Review recommended", PillTone.REVIEW_RECOMMENDED),
                    ),
                    action = HeaderAction("Open app info") {},
                ),
                icon = { HeaderAreaIcon(NetMeterIcons.App) },
            )
            HeaderCard(
                title = "NetLucid",
                details = HeaderDetails(subtitle = listOf("Version 0.96.0 (9600)")),
                icon = { BrandMark() },
            )
        }
    }
}
