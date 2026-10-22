package com.teckflame.netmeter.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * NetLucid's Material 3 theme (FR-APP-002, ADR-0022).
 *
 * Follows the system light/dark setting and uses the NetLucid brand scheme ([NetMeterLightColorScheme],
 * [NetMeterDarkColorScheme]) on every Android version: no dynamic color.
 */
@Composable
fun NetMeterTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = netMeterColorScheme(darkTheme),
        typography = NetMeterTypography,
        content = content,
    )
}

/** Chooses the color scheme by [darkTheme] alone, outside the composable so the theme has no selection logic. */
internal fun netMeterColorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) NetMeterDarkColorScheme else NetMeterLightColorScheme
