package com.teckflame.netmeter.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The property harness reports a failing case with its seed and case number, so the case can be replayed. */
class EnginePropertiesTest {
    @Test
    fun failureNamesThePropertySeedAndCase() {
        val failure = runCatching {
            EngineProperties.forAll("demo") { _, case -> assertTrue("case $case", case < 3) }
        }.exceptionOrNull()
        assertEquals("demo failed at seed=7 case=3: case 3", failure?.message)
    }

    @Test
    fun everySeedRunsEveryCase() {
        var runs = 0
        EngineProperties.forAll("count") { _, _ -> runs++ }
        assertEquals(EngineProperties.SEEDS.size * EngineProperties.CASES, runs)
        assertTrue("at least 3 seeds x 500 cases", EngineProperties.SEEDS.size >= 3 && EngineProperties.CASES >= 500)
    }
}
