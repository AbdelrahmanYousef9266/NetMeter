package com.teckflame.netmeter.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * TC-V096-001 (FR-APP-002, ADR-0022): the NetLucid brand scheme is exactly the Material 3 SchemeTonalSpot of the seed
 * #0B6E79 (material-color-utilities 0.3.0, contrast 0.0), every role in light and dark, and it is the only scheme:
 * [netMeterColorScheme] takes the dark-theme flag alone (no Context, no API level), so every Android version gets it.
 * The expected values are the brand kit's seed file, copied here as a table.
 */
class ThemeTest {
    /** One color role: its name, how to read it from a scheme, and its light and dark values (ARGB). */
    private class Role(val name: String, val read: (ColorScheme) -> Color, val light: Long, val dark: Long)

    private val roles = listOf(
        Role("primary", { it.primary }, 0xFF006973, 0xFF81D3E0),
        Role("onPrimary", { it.onPrimary }, 0xFFFFFFFF, 0xFF00363C),
        Role("primaryContainer", { it.primaryContainer }, 0xFF9EEFFC, 0xFF004F57),
        Role("onPrimaryContainer", { it.onPrimaryContainer }, 0xFF004F57, 0xFF9EEFFC),
        Role("inversePrimary", { it.inversePrimary }, 0xFF81D3E0, 0xFF006973),
        Role("secondary", { it.secondary }, 0xFF4A6266, 0xFFB1CBD0),
        Role("onSecondary", { it.onSecondary }, 0xFFFFFFFF, 0xFF1C3438),
        Role("secondaryContainer", { it.secondaryContainer }, 0xFFCDE7EC, 0xFF334B4F),
        Role("onSecondaryContainer", { it.onSecondaryContainer }, 0xFF334B4F, 0xFFCDE7EC),
        Role("tertiary", { it.tertiary }, 0xFF525E7D, 0xFFBAC6EA),
        Role("onTertiary", { it.onTertiary }, 0xFFFFFFFF, 0xFF24304D),
        Role("tertiaryContainer", { it.tertiaryContainer }, 0xFFD9E2FF, 0xFF3A4664),
        Role("onTertiaryContainer", { it.onTertiaryContainer }, 0xFF3A4664, 0xFFD9E2FF),
        Role("error", { it.error }, 0xFFBA1A1A, 0xFFFFB4AB),
        Role("onError", { it.onError }, 0xFFFFFFFF, 0xFF690005),
        Role("errorContainer", { it.errorContainer }, 0xFFFFDAD6, 0xFF93000A),
        Role("onErrorContainer", { it.onErrorContainer }, 0xFF93000A, 0xFFFFDAD6),
        Role("background", { it.background }, 0xFFF5FAFB, 0xFF0E1415),
        Role("onBackground", { it.onBackground }, 0xFF171D1E, 0xFFDEE3E4),
        Role("surface", { it.surface }, 0xFFF5FAFB, 0xFF0E1415),
        Role("onSurface", { it.onSurface }, 0xFF171D1E, 0xFFDEE3E4),
        Role("surfaceVariant", { it.surfaceVariant }, 0xFFDBE4E6, 0xFF3F484A),
        Role("onSurfaceVariant", { it.onSurfaceVariant }, 0xFF3F484A, 0xFFBFC8CA),
        Role("surfaceTint", { it.surfaceTint }, 0xFF006973, 0xFF81D3E0),
        Role("inverseSurface", { it.inverseSurface }, 0xFF2B3132, 0xFFDEE3E4),
        Role("inverseOnSurface", { it.inverseOnSurface }, 0xFFECF2F3, 0xFF2B3132),
        Role("outline", { it.outline }, 0xFF6F797A, 0xFF899294),
        Role("outlineVariant", { it.outlineVariant }, 0xFFBFC8CA, 0xFF3F484A),
        Role("scrim", { it.scrim }, 0xFF000000, 0xFF000000),
        Role("surfaceBright", { it.surfaceBright }, 0xFFF5FAFB, 0xFF343A3B),
        Role("surfaceDim", { it.surfaceDim }, 0xFFD5DBDC, 0xFF0E1415),
        Role("surfaceContainerLowest", { it.surfaceContainerLowest }, 0xFFFFFFFF, 0xFF090F10),
        Role("surfaceContainerLow", { it.surfaceContainerLow }, 0xFFEFF5F6, 0xFF171D1E),
        Role("surfaceContainer", { it.surfaceContainer }, 0xFFE9EFF0, 0xFF1B2122),
        Role("surfaceContainerHigh", { it.surfaceContainerHigh }, 0xFFE3E9EA, 0xFF252B2C),
        Role("surfaceContainerHighest", { it.surfaceContainerHighest }, 0xFFDEE3E4, 0xFF303637),
    )

    @Test
    fun everyRoleOfTheLightSchemeMatchesTheSeed() {
        for (role in roles) {
            assertEquals("light ${role.name}", Color(role.light), role.read(NetMeterLightColorScheme))
        }
    }

    @Test
    fun everyRoleOfTheDarkSchemeMatchesTheSeed() {
        for (role in roles) {
            assertEquals("dark ${role.name}", Color(role.dark), role.read(NetMeterDarkColorScheme))
        }
    }

    @Test
    fun theTableCoversEveryRoleOnce() {
        assertEquals(ROLE_COUNT, roles.map { it.name }.toSet().size)
    }

    @Test
    fun theSchemeDependsOnTheDarkThemeFlagAlone() {
        // No dynamic color: the only input is the dark-theme flag, so the API level can't change the scheme.
        assertSame(NetMeterLightColorScheme, netMeterColorScheme(darkTheme = false))
        assertSame(NetMeterDarkColorScheme, netMeterColorScheme(darkTheme = true))
    }

    private companion object {
        /** The roles in the seed file (and in the light and dark schemes used by Color.kt). */
        const val ROLE_COUNT = 36
    }
}
