package com.teckflame.netmeter.core.designsystem.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * NetMeter's Material 3 theme (FR-APP-002).
 *
 * Follows the system light/dark setting. Uses dynamic color on Android 12+ and the
 * NetMeter fallback palette on Android 10–11.
 */
@Composable
fun NetMeterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = netMeterColorScheme(LocalContext.current, darkTheme, dynamicColor),
        typography = NetMeterTypography,
        content = content,
    )
}

/** Chooses the color scheme. Kept out of the composable so the theme contains no selection logic. */
internal fun netMeterColorScheme(
    context: Context,
    darkTheme: Boolean,
    dynamicColor: Boolean,
): ColorScheme = when {
    // Dynamic color requires Android 12 (API 31). The direct SDK_INT check also lets Lint verify the guard.
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    darkTheme -> NetMeterDarkColorScheme
    else -> NetMeterLightColorScheme
}
