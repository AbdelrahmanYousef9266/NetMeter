package com.teckflame.netmeter.core.designsystem.format

import com.teckflame.netmeter.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * TC-V03-007 (OD-025, UI/UX spec §3b): number formats for rates and usage. TC-V096-005 (V0.96 UX-01): every visible
 * format keeps its number and unit together with a no-break space; the spoken formats keep a plain space.
 */
class DataFormatTest {
    private fun rate(bytesPerSecond: Double) = DataFormat.rate(bytesPerSecond).let { "${it.number} ${it.unit}" }

    private fun usage(bytes: Long) = DataFormat.usage(bytes).let { "${it.number} ${it.unit}" }

    @Test
    fun ratesFollowTheSpecTable() {
        assertEquals("0.0 KILOBYTES_PER_SECOND", rate(0.0))
        assertEquals("0.4 KILOBYTES_PER_SECOND", rate(400.0))
        assertEquals("8.2 KILOBYTES_PER_SECOND", rate(8_200.0))
        assertEquals("80 KILOBYTES_PER_SECOND", rate(80_000.0))
        assertEquals("999 KILOBYTES_PER_SECOND", rate(999_000.0))
        assertEquals("1.2 MEGABYTES_PER_SECOND", rate(1_200_000.0))
        assertEquals("54.0 MEGABYTES_PER_SECOND", rate(54_000_000.0))
    }

    @Test
    fun rateThresholdsApplyToTheRoundedValue() {
        assertEquals("10 KILOBYTES_PER_SECOND", rate(9_960.0)) // not "10.0 kB/s"
        assertEquals("1.0 MEGABYTES_PER_SECOND", rate(999_600.0)) // not "1000 kB/s"
        assertEquals("0.0 KILOBYTES_PER_SECOND", rate(-5.0))
    }

    @Test
    fun usageFollowsTheSpecTable() {
        assertEquals("0 MEGABYTES", usage(0))
        assertEquals("0.1 LESS_THAN_MEGABYTES", usage(1))
        assertEquals("0.1 LESS_THAN_MEGABYTES", usage(99_999))
        assertEquals("0.1 MEGABYTES", usage(100_000))
        assertEquals("3.4 MEGABYTES", usage(3_400_000))
        assertEquals("245 MEGABYTES", usage(245_000_000))
        assertEquals("1.28 GIGABYTES", usage(1_280_000_000))
    }

    @Test
    fun usageThresholdsApplyToTheRoundedValue() {
        assertEquals("10 MEGABYTES", usage(9_960_000))
        assertEquals("1.00 GIGABYTES", usage(999_600_000))
        assertEquals("0 MEGABYTES", usage(-1))
    }

    @Test
    fun everyVisibleFormatJoinsNumberAndUnitWithANoBreakSpace() {
        DataUnit.entries.forEach { unit ->
            val visible = stringValue(unit.visible)
            assertTrue("$unit visible: $visible", visible.contains("%1\$s$NO_BREAK_SPACE"))
            assertTrue("$unit visible has a plain space before the unit: $visible", !visible.contains("%1\$s "))
        }
    }

    @Test
    fun everySpokenFormatKeepsAPlainSpace() {
        DataUnit.entries.forEach { unit ->
            val spoken = stringValue(unit.spoken)
            assertTrue("$unit spoken: $spoken", spoken.contains("%1\$s ") && !spoken.contains(NO_BREAK_SPACE))
        }
    }

    /** The value of a string resource in this module's `strings.xml`, with Android's no-break-space escape resolved. */
    private fun stringValue(id: Int): String {
        val name = R.string::class.java.fields.single { it.getInt(null) == id }.name
        val match = Regex("<string name=\"$name\">(.*?)</string>").find(STRINGS.readText())
        return requireNotNull(match) { "$name not in $STRINGS" }.groupValues[1].replace(ANDROID_ESCAPE, NO_BREAK_SPACE)
    }

    private companion object {
        /** How `strings.xml` writes U+00A0: Android's `\u` escape, a backslash followed by "u00A0". */
        const val ANDROID_ESCAPE = "\\u00A0"

        const val NO_BREAK_SPACE = "\u00A0"

        /** Unit tests run in the module's directory. */
        val STRINGS = File("src/main/res/values/strings.xml")
    }
}
