package com.teckflame.netmeter.core.domain.model.finding

import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.accessibility
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.create
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.item
import com.teckflame.netmeter.core.domain.model.finding.FindingFixtures.notificationAccess
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TC-V05-002 (FR-DETECT-002; Component Architecture § Classification ceilings): every (evidence level,
 * classification) pair, 4 × 5 = 20. Level 1 uses two items, so only the ceiling decides; level 4 is always
 * rejected because no source is admissible (FR-DETECT-008).
 */
class ClassificationCeilingTest {
    private val expectedCeiling = mapOf(
        EvidenceLevel.CAPABILITY to Classification.SUSPICIOUS,
        EvidenceLevel.OBSERVED_BEHAVIOR to Classification.SUSPICIOUS,
        EvidenceLevel.SUSPICIOUS_CORRELATION to Classification.HIGH_RISK,
        EvidenceLevel.MALICIOUS_EVIDENCE to Classification.CONFIRMED_THREAT,
    )

    @Test
    fun ceilingsAreAsDocumented() {
        EvidenceLevel.entries.forEach { level -> assertEquals(expectedCeiling[level], level.ceiling) }
        assertEquals(listOf(1, 2, 3, 4), EvidenceLevel.entries.map { it.rank })
    }

    @Test
    fun everyPairIsAllowedUpToTheCeilingAndRejectedAbove() {
        var pairs = 0
        EvidenceLevel.entries.forEach { level ->
            Classification.entries.forEach { classification ->
                pairs++
                val result = create(classification, listOf(accessibility, notificationAccess, item(level)))
                val expected = when {
                    level == EvidenceLevel.MALICIOUS_EVIDENCE ->
                        FindingResult.Rejected(FindingViolation.INADMISSIBLE_LEVEL_FOUR_SOURCE)

                    classification > level.ceiling -> FindingResult.Rejected(FindingViolation.ABOVE_CEILING)

                    else -> null
                }
                if (expected == null) {
                    val finding = (result as FindingResult.Created).finding
                    assertEquals("$level / $classification", classification, finding.classification)
                    assertEquals("$level / $classification", level, finding.evidenceLevel)
                } else {
                    assertEquals("$level / $classification", expected, result)
                }
            }
        }
        assertEquals(20, pairs)
    }

    @Test
    fun severityOrderIsAsDocumented() {
        assertEquals(
            listOf(
                Classification.NORMAL,
                Classification.INFORMATIONAL,
                Classification.SUSPICIOUS,
                Classification.HIGH_RISK,
                Classification.CONFIRMED_THREAT,
            ),
            Classification.entries.sorted(),
        )
    }
}
