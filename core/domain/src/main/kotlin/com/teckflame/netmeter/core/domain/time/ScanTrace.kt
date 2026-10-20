package com.teckflame.netmeter.core.domain.time

/**
 * Marks the parts of an app scan for a system trace (V0.95 step 4, OD-105, TC-V095-008), so the scan's time can be
 * read with `perfetto` on a build that the instrumented checks can't run on (the `benchmark` build type). Implemented
 * in `:core:data` over Android's async trace sections; tests and the default use [None].
 *
 * Section names are the fixed strings of [ScanSections] only: never an app name, package name, or other data. Tracing
 * changes nothing the scan does; with tracing off the Android implementation returns at once.
 */
interface ScanTrace {
    /** Starts [section] and returns the cookie that [end] takes for it. */
    fun begin(section: String): Int

    /** Ends [section] started with [cookie]. */
    fun end(section: String, cookie: Int)

    companion object {
        /** No tracing (the default and every test). */
        val None: ScanTrace = object : ScanTrace {
            override fun begin(section: String): Int = 0

            override fun end(section: String, cookie: Int) = Unit
        }
    }
}

/** The fixed section names of an app scan: the whole scan, then one per lap in `ScanTimings`' order. */
object ScanSections {
    const val SCAN = "NetMeter scan"

    /** One section per lap, in the order the scan takes them (`ScanTimings`' parts). */
    val PARTS: List<String> = listOf(
        "NetMeter scan: inventory",
        "NetMeter scan: rules",
        "NetMeter scan: history read",
        "NetMeter scan: correlation",
        "NetMeter scan: baseline",
        "NetMeter scan: report",
        "NetMeter scan: seen",
        "NetMeter scan: marks read",
        "NetMeter scan: installed ids",
        "NetMeter scan: apply marks",
        "NetMeter scan: remove marks",
        "NetMeter scan: assemble",
    )
}
