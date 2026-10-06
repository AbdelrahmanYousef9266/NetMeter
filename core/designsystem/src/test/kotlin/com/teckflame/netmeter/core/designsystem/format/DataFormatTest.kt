package com.teckflame.netmeter.core.designsystem.format

import org.junit.Assert.assertEquals
import org.junit.Test

/** TC-V03-007 (OD-025, UI/UX spec §3b): number formats for rates and usage. */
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
}
