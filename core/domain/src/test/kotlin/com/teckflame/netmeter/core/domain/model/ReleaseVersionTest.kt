package com.teckflame.netmeter.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun formatsAsRoadmapVersion() {
        assertEquals("0.2", ReleaseVersion(0, 2).toString())
        assertEquals("0.95", ReleaseVersion(0, 95).toString())
    }

    @Test
    fun ordersByMajorThenMinor() {
        assertTrue(ReleaseVersion(0, 9) < ReleaseVersion(0, 95))
        assertTrue(ReleaseVersion(0, 95) < ReleaseVersion(1, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeMinor() {
        ReleaseVersion(0, -1)
    }
}
