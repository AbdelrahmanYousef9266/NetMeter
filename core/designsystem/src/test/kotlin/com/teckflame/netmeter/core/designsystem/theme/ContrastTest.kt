package com.teckflame.netmeter.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * TC-V095-003, TC-V096-001 (NFR-A11Y-003, WCAG 2.1 AA 1.4.3 and 1.4.11): every text and essential-graphic color pair
 * the screens use, in the NetLucid brand scheme's light and dark variants (ADR-0022: the only scheme, on every Android
 * version, so nothing is left to check by hand), meets 4.5:1 for text and 3:1 for user-interface components and
 * graphics. The pairs are the V0.96 UI Polish Review's §6 table (C01–C33; C32 and C33 added in step 5 for the header
 * card on `secondaryContainer`). Computed with WCAG 2.1's relative luminance
 * and contrast ratio formulas. The text pairs are checked at 4.5:1 even where the text is large.
 */
class ContrastTest {
    /** A foreground on a background, where the screens use it. */
    private class ColorPair(
        val use: String,
        val foreground: (ColorScheme) -> Color,
        val background: (ColorScheme) -> Color,
    )

    private val textPairs = listOf(
        ColorPair("C01 body text on the screen", { it.onSurface }, { it.surface }),
        ColorPair("C02 body text on the background", { it.onBackground }, { it.background }),
        ColorPair("C03 secondary text, labels, source lines", { it.onSurfaceVariant }, { it.surface }),
        ColorPair("C04 section headings, text buttons, links", { it.primary }, { it.surface }),
        ColorPair("C05 filled button", { it.onPrimary }, { it.primary }),
        ColorPair("C06 header card, summary line", { it.onPrimaryContainer }, { it.primaryContainer }),
        ColorPair("C07 New label, tonal button, selected chip", { it.onSecondaryContainer }, { it.secondaryContainer }),
        ColorPair("C08 Review recommended label", { it.onTertiaryContainer }, { it.tertiaryContainer }),
        ColorPair("C09 For your information label", { it.onSurfaceVariant }, { it.surfaceVariant }),
        ColorPair("C10 text in a filled card", { it.onSurface }, { it.surfaceContainerHighest }),
        ColorPair("C11 secondary text in a filled card", { it.onSurfaceVariant }, { it.surfaceContainerHighest }),
        ColorPair("C12 expandable heading in a filled card", { it.primary }, { it.surfaceContainerHighest }),
        ColorPair("C13 text in an outlined or elevated card", { it.onSurface }, { it.surfaceContainerLow }),
        ColorPair("C14 dialog title", { it.onSurface }, { it.surfaceContainerHigh }),
        ColorPair("C15 dialog text", { it.onSurfaceVariant }, { it.surfaceContainerHigh }),
        ColorPair("C16 dialog buttons", { it.primary }, { it.surfaceContainerHigh }),
        ColorPair("C17 error button in a dialog (Delete, Reset)", { it.error }, { it.surfaceContainerHigh }),
        ColorPair("C18 error outlined button on the screen", { it.error }, { it.surface }),
        ColorPair("C19 error filled button", { it.onError }, { it.error }),
        ColorPair("C20 error container text", { it.onErrorContainer }, { it.errorContainer }),
        ColorPair("C21 snackbar text", { it.inverseOnSurface }, { it.inverseSurface }),
        ColorPair("C22 snackbar action", { it.inversePrimary }, { it.inverseSurface }),
        ColorPair("C32 header card: name, subtitle lines", { it.onSecondaryContainer }, { it.secondaryContainer }),
    )

    private val graphicPairs = listOf(
        ColorPair("C23 icons (Up, Settings, Check again, chevrons)", { it.onSurfaceVariant }, { it.surface }),
        ColorPair("C24 outlined button, chip, and segmented button borders", { it.outline }, { it.surface }),
        ColorPair("C25 error outlined button border", { it.error }, { it.surface }),
        ColorPair("C26 selected radio button, progress bar", { it.primary }, { it.surface }),
        ColorPair("C27 icons in a filled card (expand, collapse)", { it.onSurface }, { it.surfaceContainerHighest }),
        ColorPair("C28 empty-state icon", { it.onSurfaceVariant }, { it.surface }),
        ColorPair("C29 the brand tile on the screen", { BrandTeal }, { it.surface }),
        ColorPair("C30 the white glyph on the brand tile", { GLYPH }, { BrandTeal }),
        ColorPair("C31 the lit node on the brand tile", { LIT_NODE }, { BrandTeal }),
        ColorPair("C33 the header card's filled button against the card", { it.primary }, { it.secondaryContainer }),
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
    fun everyPairOfTheReviewIsChecked() {
        assertEquals(REVIEW_PAIRS, textPairs.size + graphicPairs.size)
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
        const val REVIEW_PAIRS = 33

        /** The glyph's colours on [BrandTeal] (the launcher icon, the launch screen, the in-app mark). */
        val GLYPH = Color(0xFFFFFFFF)
        val LIT_NODE = Color(0xFF8FF0E6)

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
