package com.teckflame.netmeter.core.domain.model

/** Whether a product area exists in the installed version (FR-DASH-002). */
sealed interface Availability {
    /** Not implemented yet. Planned for [targetVersion] in the roadmap. */
    data class Planned(val targetVersion: ReleaseVersion) : Availability

    /** Implemented in the installed version. No product area is available in V0.1. */
    data object Available : Availability
}
