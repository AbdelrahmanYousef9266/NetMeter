package com.teckflame.netmeter.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * TC-V095-003 (NFR-A11Y-003, WCAG 2.1 AA 1.4.3 and 1.4.11): every text and essential-graphic color pair the screens use
 * in the fallback light and dark palettes (Android 10–11; dynamic color is checked by hand on the phone, V0.95 step 5)
 * meets 4.5:1 for text and 3:1 for user-interface components and graphics. Computed with WCAG 2.1's relative luminance
 * and contrast ratio formulas. The text pairs are checked at 4.5:1 even where the text is large.
 */
class ContrastTest {
    /** A foreground on a background, where the screens use it, and its minimum ratio. */
    private class ColorPair(
        val use: String,
        val foreground: (ColorScheme) -> Color,
        val background: (ColorScheme) -> Color,
    )

    private val textPairs = listOf(
        ColorPair("body text on the screen", { it.onSurface }, { it.surface }),
        ColorPair("body text on the background", { it.onBackground }, { it.background }),
        ColorPair("secondary text and labels", { it.onSurfaceVariant }, { it.surface }),
        ColorPair("section headings, text buttons", { it.primary }, { it.surface }),
        ColorPair("filled button (Try again)", { it.onPrimary }, { it.primary }),
        ColorPair("banner, New label, selected chip", { it.onSecondaryContainer }, { it.secondaryContainer }),
        ColorPair("Review recommended label", { it.onTertiaryContainer }, { it.tertiaryContainer }),
        ColorPair("For your information label", { it.onSurfaceVariant }, { it.surfaceVariant }),
        ColorPair("text in a filled card", { it.onSurface }, { it.surfaceContainerHighest }),
        ColorPair("source lines in a filled card", { it.onSurfaceVariant }, { it.surfaceContainerHighest }),
        ColorPair("expandable heading in a filled card", { it.primary }, { it.surfaceContainerHighest }),
        ColorPair("dialog title", { it.onSurface }, { it.surfaceContainerHigh }),
        ColorPair("dialog text", { it.onSurfaceVariant }, { it.surfaceContainerHigh }),
        ColorPair("dialog buttons", { it.primary }, { it.surfaceContainerHigh }),
        ColorPair("confirm button of Delete all and a shorter period", { it.error }, { it.surfaceContainerHigh }),
        ColorPair("snackbar text", { it.inverseOnSurface }, { it.inverseSurface }),
    )

    private val graphicPairs = listOf(
        ColorPair("icons (Up, Settings, Check again, chevrons)", { it.onSurfaceVariant }, { it.surface }),
        ColorPair("outlined button, chip, and segmented button borders", { it.outline }, { it.surface }),
        ColorPair("selected radio button, progress bar", { it.primary }, { it.surface }),
        ColorPair("icons in a filled card (expand, collapse)", { it.onSurface }, { it.surfaceContainerHighest }),
    )

    private val schemes = mapOf("light" to NetMeterLightColorScheme, "dark" to NetMeterDarkColorScheme)

    @Test
    fun textPairsMeetFourAndAHalfToOne() {
        assertPairs(textPairs, TEXT_MINIMUM)
    }

    @Test
    fun graphicPairsMeetThreeToOne() {
        assertPairs(graphicPairs, GRAPHIC_MINIMUM)
    }

    @Test
    fun theFormulaMatchesWcagsKnownValues() {
        assertEquals(21.0, contrast(Color.Black, Color.White), DELTA)
        assertEquals(1.0, contrast(Color(0xFF777777), Color(0xFF777777)), DELTA)
        // #767676 on white is the lightest grey that meets 4.5:1 (4.54:1).
        assertEquals(4.54, contrast(Color(0xFF767676), Color.White), 0.01)
    }

    private fun assertPairs(pairs: List<ColorPair>, minimum: Double) {
        val failures = schemes.flatMap { (name, scheme) ->
            pairs.mapNotNull { pair ->
                val ratio = contrast(pair.foreground(scheme), pair.background(scheme))
                if (ratio < minimum) "$name, ${pair.use}: %.2f:1 < $minimum:1".format(ratio) else null
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private companion object {
        const val TEXT_MINIMUM = 4.5
        const val GRAPHIC_MINIMUM = 3.0
        const val DELTA = 0.001

        /** WCAG 2.1 relative luminance of an opaque sRGB color. */
        fun luminance(color: Color): Double {
            fun channel(value: Float): Double =
                if (value <= 0.04045f) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
        }

        /** WCAG 2.1 contrast ratio, (L1 + 0.05) / (L2 + 0.05) with L1 the lighter. */
        fun contrast(a: Color, b: Color): Double {
            val (lighter, darker) = listOf(luminance(a), luminance(b)).sortedDescending()
            return (lighter + 0.05) / (darker + 0.05)
        }
    }
}
