package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture tests for the usage-events API check (TC-V03-018, PRIV-CTRL-012, ADR-0013). Each file in
 * `usage-api/forbidden/` is production-style code that references one forbidden API and must fail; the file in
 * `usage-api/allowed/` uses NetworkStatsManager and mentions the forbidden names only in comments, and must pass.
 */
class UsageApiVerificationTest {
    private fun fixture(path: String): String =
        requireNotNull(javaClass.getResource("/usage-api/$path")) { "Missing fixture $path" }.readText()

    private fun violations(path: String): List<String> {
        val result = findForbiddenUsageApis(path, fixture(path))
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun networkStatsManagerAndCommentsPass() {
        assertEquals(emptyList<String>(), violations("allowed/NetworkStatsOnly.kt"))
    }

    @Test
    fun everyForbiddenApiFails() {
        FORBIDDEN_USAGE_APIS.forEach { api ->
            val result = violations("forbidden/$api.kt")
            assertTrue(
                "$api must be reported, got $result",
                result.any { it.endsWith("forbidden usage-events API reference: $api") },
            )
        }
    }

    @Test
    fun reflectionByNameInJavaFails() {
        assertEquals(
            listOf("forbidden/Reflection.java:6: forbidden usage-events API reference: UsageStatsManager"),
            violations("forbidden/Reflection.java"),
        )
    }

    @Test
    fun violationsReportTheLine() {
        assertEquals(
            listOf("forbidden/UsageEvents.kt:4: forbidden usage-events API reference: UsageEvents"),
            violations("forbidden/UsageEvents.kt"),
        )
    }

    @Test
    fun theForbiddenListCoversTheRequiredApis() {
        // ADR-0013 decision 4. Removing a name from the list must fail this test, not pass silently.
        assertEquals(
            setOf(
                "UsageStatsManager", "UsageEvents", "UsageStats", "queryUsageStats", "queryEvents",
                "queryEventStats", "queryAndAggregateUsageStats", "USAGE_STATS_SERVICE",
            ),
            FORBIDDEN_USAGE_APIS.toSet(),
        )
    }

    @Test
    fun commentsAreRemovedButStringsAndLineBreaksAreKept() {
        val source = "val a = \"// UsageStats\" // UsageEvents\n/* queryEvents\n */ val b = 1"

        val cleaned = withoutComments(source)

        assertTrue(cleaned, cleaned.contains("\"// UsageStats\""))
        assertTrue(cleaned, !cleaned.contains("UsageEvents") && !cleaned.contains("queryEvents"))
        assertEquals(source.lines().size, cleaned.lines().size)
        assertEquals(listOf("snippet:1: forbidden usage-events API reference: UsageStats"), findForbiddenUsageApis("snippet", source))
    }
}
