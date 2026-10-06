package com.teckflame.netmeter.core.designsystem.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.teckflame.netmeter.core.designsystem.R
import java.util.Locale
import kotlin.math.roundToLong

/** A unit with its visible format ("80 kB/s") and its spoken format for TalkBack ("80 kilobytes per second"). */
enum class DataUnit(@param:StringRes val visible: Int, @param:StringRes val spoken: Int) {
    KILOBYTES_PER_SECOND(R.string.core_designsystem_kb_per_second, R.string.core_designsystem_kb_per_second_spoken),
    MEGABYTES_PER_SECOND(R.string.core_designsystem_mb_per_second, R.string.core_designsystem_mb_per_second_spoken),
    MEGABYTES(R.string.core_designsystem_mb, R.string.core_designsystem_mb_spoken),
    GIGABYTES(R.string.core_designsystem_gb, R.string.core_designsystem_gb_spoken),

    /** "Less than 0.1 MB": usage above 0 and below 0.1 MB. */
    LESS_THAN_MEGABYTES(R.string.core_designsystem_less_than_mb, R.string.core_designsystem_less_than_mb_spoken),
}

/** A number already formatted for display, with its unit. */
data class FormattedData(val number: String, val unit: DataUnit)

/**
 * Number formats of the UI/UX Specification §3b (OD-025): SI units (1 kB = 1000 bytes), English number format.
 * Pure Kotlin, JVM-tested; screens turn the result into text with [text] and [spokenText].
 */
object DataFormat {
    /**
     * Rate: below 10 kB/s with 1 decimal; 10 to below 1000 kB/s without decimals; from 1000 kB/s in MB/s with
     * 1 decimal. The thresholds apply to the rounded value, so 9.96 kB/s is "10 kB/s", not "10.0 kB/s".
     */
    fun rate(bytesPerSecond: Double): FormattedData {
        val kilobytes = bytesPerSecond.coerceAtLeast(0.0) / KILO
        return when {
            roundedTenths(kilobytes) < SMALL -> FormattedData(oneDecimal(kilobytes), DataUnit.KILOBYTES_PER_SECOND)

            kilobytes.roundToLong() < KILO.toLong() ->
                FormattedData(noDecimals(kilobytes), DataUnit.KILOBYTES_PER_SECOND)

            else -> FormattedData(oneDecimal(kilobytes / KILO), DataUnit.MEGABYTES_PER_SECOND)
        }
    }

    /**
     * Usage: "0 MB"; above 0 and below 0.1 MB "Less than 0.1 MB"; below 10 MB with 1 decimal; below 1000 MB
     * without decimals; from 1000 MB in GB with 2 decimals.
     */
    fun usage(bytes: Long): FormattedData {
        val megabytes = bytes.coerceAtLeast(0) / MEGA
        return when {
            bytes <= 0 -> FormattedData("0", DataUnit.MEGABYTES)
            megabytes < SMALLEST_SHOWN_MB -> FormattedData("0.1", DataUnit.LESS_THAN_MEGABYTES)
            roundedTenths(megabytes) < SMALL -> FormattedData(oneDecimal(megabytes), DataUnit.MEGABYTES)
            megabytes.roundToLong() < KILO.toLong() -> FormattedData(noDecimals(megabytes), DataUnit.MEGABYTES)
            else -> FormattedData(String.format(Locale.US, "%.2f", megabytes / KILO), DataUnit.GIGABYTES)
        }
    }

    private fun roundedTenths(value: Double) = (value * TENTHS).roundToLong() / TENTHS

    private fun oneDecimal(value: Double) = String.format(Locale.US, "%.1f", value)

    private fun noDecimals(value: Double) = String.format(Locale.US, "%.0f", value)

    private const val KILO = 1_000.0
    private const val MEGA = 1_000_000.0
    private const val SMALL = 10.0
    private const val TENTHS = 10.0
    private const val SMALLEST_SHOWN_MB = 0.1
}

/** The visible text, for example "1.2 MB/s". */
@Composable
fun FormattedData.text(): String = stringResource(unit.visible, number)

/** The text TalkBack reads, for example "1.2 megabytes per second". */
@Composable
fun FormattedData.spokenText(): String = stringResource(unit.spoken, number)
