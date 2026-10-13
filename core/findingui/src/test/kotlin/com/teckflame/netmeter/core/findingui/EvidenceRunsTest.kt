package com.teckflame.netmeter.core.findingui

import org.junit.Assert.assertEquals
import org.junit.Test

/** V0.7 step 10d: consecutive items with the same key form one run; order is kept; separated items stay apart. */
class EvidenceRunsTest {
    @Test
    fun consecutiveItemsWithTheSameKeyShareARun() {
        val items = listOf("a1", "b1", "b2", "a2", "a3", "c1")
        assertEquals(
            listOf(listOf("a1"), listOf("b1", "b2"), listOf("a2", "a3"), listOf("c1")),
            items.consecutiveRuns { it.first() },
        )
        assertEquals(emptyList<List<String>>(), emptyList<String>().consecutiveRuns { it })
        assertEquals(listOf(listOf("x")), listOf("x").consecutiveRuns { it })
    }
}
