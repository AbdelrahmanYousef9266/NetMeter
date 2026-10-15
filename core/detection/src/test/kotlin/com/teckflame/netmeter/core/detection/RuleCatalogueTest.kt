package com.teckflame.netmeter.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * TC-V07-003 (FR-DETECT-004, OD-067): the rule registry and the rule catalogue agree, in both directions. Every
 * registered rule has a section `### <ID> <title>` in `docs/03-architecture/detection-rules.md` with the same version,
 * a rationale, and known false positives; every such section has a registered rule; the registry has no repeated id.
 * Sections headed `### Planned: <ID> …` are rules not registered yet and are not checked.
 */
class RuleCatalogueTest {
    private data class Section(val id: String, val version: Int?, val rationale: String?, val falsePositives: String?)

    private val catalogue: List<Section> by lazy {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "docs/03-architecture/detection-rules.md") }
            .firstOrNull { it.isFile }
            ?: error("docs/03-architecture/detection-rules.md not found above ${File("").absolutePath}")
        val lines = file.readLines()
        val starts = lines.indices.filter { SECTION.matches(lines[it]) } + lines.size
        starts.zipWithNext().map { (from, to) ->
            val body = lines.subList(from + 1, to).takeWhile { !it.startsWith("## ") }
            Section(
                id = SECTION.find(lines[from])!!.groupValues[1],
                version = body.firstNotNullOfOrNull { VERSION.find(it)?.groupValues?.get(1)?.toInt() },
                rationale = body.firstNotNullOfOrNull { RATIONALE.find(it)?.groupValues?.get(1)?.trim() },
                falsePositives = body.firstNotNullOfOrNull { FALSE_POSITIVES.find(it)?.groupValues?.get(1)?.trim() },
            )
        }
    }

    @Test
    fun everyRegisteredRuleHasASectionWithTheSameVersion() {
        val sections = catalogue.associateBy { it.id }
        RuleRegistry.all.forEach { rule ->
            val section = sections[rule.id] ?: error("No catalogue section for registered rule ${rule.id}")
            assertEquals("version of ${rule.id}", rule.version, section.version)
            assertTrue("rationale of ${rule.id}", !section.rationale.isNullOrBlank())
            assertTrue("known false positives of ${rule.id}", !section.falsePositives.isNullOrBlank())
        }
    }

    @Test
    fun everySectionHasARegisteredRule() {
        val registered = RuleRegistry.all.map { it.id }.toSet()
        catalogue.forEach { assertTrue("catalogue section ${it.id} has no registered rule", it.id in registered) }
        assertEquals("one section per rule", catalogue.map { it.id }.distinct(), catalogue.map { it.id })
        assertEquals(registered, catalogue.map { it.id }.toSet())
    }

    @Test
    fun registryHasSixteenUniqueRulesAndRefusesRepeatedIds() {
        // V0.9 step 7: B-01 joins R-01..R-09, NS-01..NS-04, C-01, C-02.
        assertEquals(16, RuleRegistry.all.size)
        assertEquals(RuleRegistry.all.size, RuleRegistry.all.map { it.id }.toSet().size)
        assertTrue(RuleRegistry.all.all { it.version >= 1 })
        val twice = RuleRegistry.all + RuleRegistry.all.take(2)
        val refused = runCatching { RuleRegistry.of(twice) }.exceptionOrNull()
        assertTrue("repeated ids are refused", refused is IllegalArgumentException)
        assertEquals("Repeated rule ids: [R-01, R-02]", refused?.message)
    }

    private companion object {
        val SECTION = Regex("""^### ([A-Z]{1,3}-\d{2}) .+""")
        val VERSION = Regex("""^- \*\*Version:\*\* (\d+)\b""")
        val RATIONALE = Regex("""^- \*\*Rationale:\*\*(.*)""")
        val FALSE_POSITIVES = Regex("""^- \*\*Known false positives:\*\*(.*)""")
    }
}
