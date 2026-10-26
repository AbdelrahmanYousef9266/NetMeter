package com.teckflame.netmeter.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.teckflame.netmeter.core.designsystem.component.BrandMark
import com.teckflame.netmeter.core.designsystem.component.HeaderCard
import com.teckflame.netmeter.core.designsystem.component.HeaderDetails

/**
 * V0.96 UX-19: the app's header on Settings and About & Privacy: the app's mark (drawn from the glyph drawable, not the
 * adaptive launcher icon), "NetLucid" as a heading, and "Version {name} ({code})".
 */
@Composable
internal fun AppHeader(versionName: String, versionCode: Long, modifier: Modifier = Modifier) {
    HeaderCard(
        title = stringResource(R.string.feature_settings_app_name),
        details = HeaderDetails(
            subtitle = listOf(stringResource(R.string.feature_settings_version, versionName, versionCode)),
        ),
        icon = { BrandMark() },
        modifier = modifier,
    )
}
