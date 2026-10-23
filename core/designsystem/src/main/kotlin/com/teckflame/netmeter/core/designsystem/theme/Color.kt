package com.teckflame.netmeter.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// The NetLucid brand scheme (ADR-0022, FR-APP-002): Material 3 SchemeTonalSpot from the seed #0B6E79 (Lucid Teal),
// contrast level 0.0, generated with material-color-utilities 0.3.0; every role, light and dark. Used on every Android
// version (no dynamic color). All on-color pairs are Material 3 tone pairs; ContrastTest checks the pairs the screens
// use against WCAG 2.1 AA (NFR-A11Y-003, V0.96 UI Polish Review §6).

/**
 * Lucid Teal, the brand colour (ADR-0022): the launcher icon's background, the launch screen, and the tile behind the
 * in-app mark ([com.teckflame.netmeter.core.designsystem.component.BrandMark]); the same in light and dark. The white
 * glyph and the lit node on it are checked by ContrastTest (C29–C31).
 */
internal val BrandTeal: Color = Color(0xFF0B6E79)

internal val NetMeterLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF006973),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF9EEFFC),
    onPrimaryContainer = Color(0xFF004F57),
    inversePrimary = Color(0xFF81D3E0),
    secondary = Color(0xFF4A6266),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE7EC),
    onSecondaryContainer = Color(0xFF334B4F),
    tertiary = Color(0xFF525E7D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD9E2FF),
    onTertiaryContainer = Color(0xFF3A4664),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF5FAFB),
    onBackground = Color(0xFF171D1E),
    surface = Color(0xFFF5FAFB),
    onSurface = Color(0xFF171D1E),
    surfaceVariant = Color(0xFFDBE4E6),
    onSurfaceVariant = Color(0xFF3F484A),
    surfaceTint = Color(0xFF006973),
    inverseSurface = Color(0xFF2B3132),
    inverseOnSurface = Color(0xFFECF2F3),
    outline = Color(0xFF6F797A),
    outlineVariant = Color(0xFFBFC8CA),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF5FAFB),
    surfaceDim = Color(0xFFD5DBDC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF5F6),
    surfaceContainer = Color(0xFFE9EFF0),
    surfaceContainerHigh = Color(0xFFE3E9EA),
    surfaceContainerHighest = Color(0xFFDEE3E4),
)

internal val NetMeterDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF81D3E0),
    onPrimary = Color(0xFF00363C),
    primaryContainer = Color(0xFF004F57),
    onPrimaryContainer = Color(0xFF9EEFFC),
    inversePrimary = Color(0xFF006973),
    secondary = Color(0xFFB1CBD0),
    onSecondary = Color(0xFF1C3438),
    secondaryContainer = Color(0xFF334B4F),
    onSecondaryContainer = Color(0xFFCDE7EC),
    tertiary = Color(0xFFBAC6EA),
    onTertiary = Color(0xFF24304D),
    tertiaryContainer = Color(0xFF3A4664),
    onTertiaryContainer = Color(0xFFD9E2FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1415),
    onBackground = Color(0xFFDEE3E4),
    surface = Color(0xFF0E1415),
    onSurface = Color(0xFFDEE3E4),
    surfaceVariant = Color(0xFF3F484A),
    onSurfaceVariant = Color(0xFFBFC8CA),
    surfaceTint = Color(0xFF81D3E0),
    inverseSurface = Color(0xFFDEE3E4),
    inverseOnSurface = Color(0xFF2B3132),
    outline = Color(0xFF899294),
    outlineVariant = Color(0xFF3F484A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF343A3B),
    surfaceDim = Color(0xFF0E1415),
    surfaceContainerLowest = Color(0xFF090F10),
    surfaceContainerLow = Color(0xFF171D1E),
    surfaceContainer = Color(0xFF1B2122),
    surfaceContainerHigh = Color(0xFF252B2C),
    surfaceContainerHighest = Color(0xFF303637),
)
