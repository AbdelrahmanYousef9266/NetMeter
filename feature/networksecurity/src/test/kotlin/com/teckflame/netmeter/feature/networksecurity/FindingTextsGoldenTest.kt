package com.teckflame.netmeter.feature.networksecurity

import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.testing.golden.AndroidStringResources
import com.teckflame.netmeter.core.testing.golden.recordOrCompare
import com.teckflame.netmeter.core.testing.golden.repositoryRoot
import com.teckflame.netmeter.core.testing.golden.resourceNames
import com.teckflame.netmeter.core.testing.networksecurity.NetworkSecurityTestData
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * TC-V07-022 part 1 (V0.7 Plan §13 step 10, OD-074; RISK-059): the English text Network Security shows today for
 * every finding of rules NS-01..NS-04, recorded **before** any string moves to `:core:findingui`. After the move the
 * same record must come out byte for byte.
 *
 * Inputs: all 1,440 snapshots of `NetworkSecurityTestData` through the real rules (`TestFindingRules`), rendered by
 * this module's own mapping (`toItem`, `labelRes`) the way `NetworkSecurityFindings` shows a finding: title,
 * classification label, summary, why, evidence level, each evidence line with its source ("{checked}" for the time),
 * what this doesn't show, and the actions. Strings are read from `strings.xml` as aapt2 compiles them
 * (`AndroidStringResources`); the instrumented `StringTemplatesTest` proves on CI that each template equals Android's.
 *
 * One line per field and key: `networksecurity | <field> | <key>{args} | <text>`, sorted, LF. A key that would render
 * two different texts fails. The record covers every summary, why, and does-not-prove key and every action of the NS
 * rules in `rule-outputs.txt`.
 *
 * **Recording** (once, never in CI): `./gradlew :feature:networksecurity:testDebugUnitTest
 * --tests "*FindingTextsGoldenTest" "-Pnetmeter.recordFindingTexts=true"`; it also writes the string templates for
 * the instrumented check (`src/androidTest/assets/golden/string-templates.txt`).
 */
class FindingTextsGoldenTest {
    private val strings = AndroidStringResources.parse(File(MODULE, "src/main/res/values/strings.xml"))
    private val names = resourceNames(R.string::class.java)

    @Test
    fun findingTextsMatchTheRecord() {
        recordOrCompare(File(MODULE, RECORD), lines().map { (key, text) -> "$key | $text" }, PROPERTY)
        recordOrCompare(File(MODULE, TEMPLATES), strings.templateLines(), PROPERTY)
    }

    @Test
    fun theRecordCoversEveryKeyOfTheRuleSnapshot() {
        val expected = ruleSnapshotKeys()
        assertTrue("rule-outputs.txt has NS-rule keys", expected.size >= 10)
        assertEquals("keys of rule-outputs.txt without text", emptySet<String>(), expected - lines().keys)
    }

    private fun lines(): Map<String, String> {
        val rendered = mutableMapOf<String, MutableSet<String>>()
        fun add(field: String, key: String, text: String) {
            rendered.getOrPut("networksecurity | $field | $key") { mutableSetOf() } += text
        }
        NetworkSecurityTestData.allSnapshots.forEach { snapshot ->
            TestFindingRules.network.evaluate(snapshot, Instant.EPOCH).forEach { finding ->
                val explanation = finding.explanation
                val item = finding.toItem()
                if (item == null) {
                    add("summary", explanation.summary.label(), NO_TEXT)
                    return@forEach
                }
                add("title", finding.ruleId, text(item.title))
                add("label", finding.classification.name, text(item.label))
                add("summary", explanation.summary.label(), text(item.summary))
                add("why", explanation.whyClassified.label(), text(item.why))
                add("doesNotProve", explanation.whatThisDoesNotProve?.label() ?: "-", text(item.doesNotShow))
                if (finding.evidenceLevel == EvidenceLevel.CAPABILITY) {
                    add("evidenceLevel", "CAPABILITY", text(R.string.feature_networksecurity_evidence_level_capability))
                }
                finding.evidence.zip(item.evidence).forEach { (evidence, line) ->
                    val detail = evidence.detail.toSortedMap().entries
                        .joinToString(",", "{", "}") { "${it.key}=${it.value}" }
                    val words = line.argument?.let { text(line.text, text(it)) } ?: text(line.text)
                    add("evidence", "${evidence.kind}$detail", words)
                    val source = text(line.source)
                    add("evidenceSource", evidence.source.name, source)
                    val from = text(R.string.feature_networksecurity_evidence_from, source, CHECKED)
                    add("evidenceFrom", evidence.source.name, from)
                }
                item.actions.forEach { action ->
                    add("action", action.name, action.labelRes()?.let { text(it) } ?: NO_TEXT)
                }
            }
        }
        val ambiguous = rendered.filterValues { it.size > 1 }
        assertEquals("one text per key", emptyMap<String, Set<String>>(), ambiguous)
        return rendered.mapValues { it.value.single() }.toSortedMap()
    }

    /** The summary, why, and does-not-prove keys and the actions of every NS line of the snapshot. */
    private fun ruleSnapshotKeys(): Set<String> {
        val snapshot = File(repositoryRoot(), "core/detection/src/test/resources/snapshot/rule-outputs.txt")
        return snapshot.readLines().filter { it.contains(" | rule=NS-") }.flatMap { line ->
            val fields = line.split(" | ").filter { "=" in it }
                .associate { it.substringBefore("=") to it.substringAfter("=") }
            listOf("summary", "why", "doesNotProve").map { "networksecurity | $it | ${fields.getValue(it)}" } +
                fields.getValue("actions").split(",").map { "networksecurity | action | $it" }
        }.toSet()
    }

    private fun TextKey.label(): String =
        key + args.toSortedMap().entries.joinToString(",", "{", "}") { "${it.key}=${it.value}" }

    private fun text(id: Int, vararg args: String): String =
        strings.render(names[id] ?: error("No resource name for $id"), args.toList())

    private companion object {
        val MODULE: File = File(repositoryRoot(), "feature/networksecurity")
        const val RECORD = "src/test/resources/golden/finding-texts.txt"
        const val TEMPLATES = "src/androidTest/assets/golden/string-templates.txt"
        const val PROPERTY = "netmeter.recordFindingTexts"
        const val CHECKED = "{checked}"
        const val NO_TEXT = "<NO TEXT>"
    }
}
