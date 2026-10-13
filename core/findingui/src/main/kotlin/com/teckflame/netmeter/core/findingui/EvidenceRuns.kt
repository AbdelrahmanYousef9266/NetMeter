package com.teckflame.netmeter.core.findingui

/**
 * The items in order, grouped into runs of **consecutive** items with the same [key] (V0.7 step 10d). A finding's
 * detail shows each run's items, then one "From <source>, checked <time>" line for the run, so the source line is not
 * repeated for consecutive items from the same source at the same time (C-01's two history items, C-02's permission
 * and install-source items). Items with the same key that are not next to each other stay in separate runs.
 */
fun <T, K> List<T>.consecutiveRuns(key: (T) -> K): List<List<T>> {
    val runs = mutableListOf<MutableList<T>>()
    forEach { item ->
        val last = runs.lastOrNull()
        if (last != null && key(last.last()) == key(item)) last += item else runs += mutableListOf(item)
    }
    return runs
}
