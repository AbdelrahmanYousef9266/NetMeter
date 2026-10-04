package com.teckflame.netmeter.core.domain.model

/** A NetMeter roadmap version such as V0.2 or V0.95. */
data class ReleaseVersion(val major: Int, val minor: Int) : Comparable<ReleaseVersion> {
    init {
        require(major >= 0) { "major must not be negative: $major" }
        require(minor >= 0) { "minor must not be negative: $minor" }
    }

    override fun compareTo(other: ReleaseVersion): Int = compareValuesBy(this, other, { it.major }, { it.minor })

    /** Formatted as in the roadmap, without the "V" prefix: "0.2", "0.95". */
    override fun toString(): String = "$major.$minor"
}
