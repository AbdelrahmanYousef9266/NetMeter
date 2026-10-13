package com.teckflame.netmeter.core.detection

import com.teckflame.netmeter.core.detection.EngineProperties.forAll
import com.teckflame.netmeter.core.domain.model.finding.Finding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V07-004 (FR-DETECT-005): the same rule about the same subject gives exactly one finding, whatever the input order
 * or repetition. 3 seeds × 500 cases (EngineProperties).
 */
class DeduplicationPropertyTest {
    @Test
    fun oneFindingPerRuleAndSubjectWhateverTheOrder() = forAll("deduplication") { random, _ ->
        val distinct = List(random.nextInt(1, 8)) { EngineProperties.finding(random) }
        val input = (distinct + List(random.nextInt(0, 8)) { distinct.random(random) }).shuffled(random)

        val once = DetectionEngine.finish(input).findings
        val again = DetectionEngine.finish(input.shuffled(random)).findings

        assertEquals("ids are unique", once.map { it.id }.distinct(), once.map { it.id })
        assertEquals("every id is kept", input.map { it.id }.toSet(), once.map { it.id }.toSet())
        assertEquals("the choice does not depend on the order", once.sortedBy { it.id }, again.sortedBy { it.id })
        once.forEach { kept ->
            val same = input.filter { it.id == kept.id }
            assertEquals("never a lower classification", same.maxOf { it.classification }, kept.classification)
            assertEquals("earliest first seen", same.minOf { it.firstSeen }, kept.firstSeen)
            assertEquals("latest last seen", same.maxOf { it.lastSeen }, kept.lastSeen)
            assertTrue("kept content is one of the inputs", same.any { it.sameContentAs(kept) })
        }
    }

    @Test
    fun repetitionAloneChangesNothing() = forAll("repetition") { random, _ ->
        val findings = DetectionEngine.finish(List(random.nextInt(1, 6)) { EngineProperties.finding(random) }).findings
        val repeated = findings + findings + findings.reversed()
        assertEquals(findings, DetectionEngine.finish(repeated).findings)
    }

    @Test
    fun outputKeepsTheOrderOfFirstAppearance() {
        val random = kotlin.random.Random(EngineProperties.SEEDS.first())
        val a = EngineProperties.finding(random, "T-01")
        val b = EngineProperties.finding(random, "T-02")
        assertEquals(listOf(a.id, b.id).distinct(), DetectionEngine.finish(listOf(a, b, a)).findings.map { it.id })
    }

    private fun Finding.sameContentAs(other: Finding) = id == other.id && classification == other.classification &&
        evidence == other.evidence && explanation == other.explanation && status == other.status
}
