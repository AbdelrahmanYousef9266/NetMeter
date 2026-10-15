package com.teckflame.netmeter

import com.teckflame.netmeter.core.domain.model.appsecurity.ScanTimings

/**
 * The scan's breakdown for the phone checks (V0.7 step 11f): milliseconds only, in the scan's order; `parts` is their
 * sum, which equals `total` (consecutive laps). [start] is the elapsed real time the check measures from (the tap),
 * or null for a check without UI.
 */
internal fun ScanTimings?.lines(start: Long? = null): List<String> {
    if (this == null) return listOf("scan timings=none")
    val from = start?.let { " startMs=${startedAt - it} endMs=${finishedAt - it}" }.orEmpty()
    return listOf(
        "scan totalMs=$totalMs partsMs=$partsMs$from",
        "scan inventoryMs=$inventoryMs rulesMs=$rulesMs historyReadMs=$historyReadMs correlationMs=$correlationMs " +
            "baselineMs=$baselineMs reportMs=$reportMs seenMs=$seenMs",
        "scan marksReadMs=$marksReadMs installedIdsMs=$installedIdsMs applyMarksMs=$applyMarksMs " +
            "removeMarksMs=$removeMarksMs assembleMs=$assembleMs",
        // V0.9 step 7: concurrent with the parts above, so not in partsMs.
        "scan baselineReadMs=$baselineReadMs baselineStatMs=$baselineStatMs",
    )
}
