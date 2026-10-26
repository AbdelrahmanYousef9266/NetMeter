package com.teckflame.netmeter.core.findingui

import com.teckflame.netmeter.core.domain.model.correlation.CorrelationStatus
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.findingui.app.TextArg
import com.teckflame.netmeter.core.findingui.app.UiPlural
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.findingui.app.descriptionRes
import com.teckflame.netmeter.core.findingui.app.doesNotProveText
import com.teckflame.netmeter.core.findingui.app.labelRes
import com.teckflame.netmeter.core.findingui.app.nameRes
import com.teckflame.netmeter.core.findingui.app.statusText
import com.teckflame.netmeter.core.findingui.app.summaryText
import com.teckflame.netmeter.core.findingui.app.text
import com.teckflame.netmeter.core.findingui.app.whatChangedText
import com.teckflame.netmeter.core.findingui.app.whyText
import com.teckflame.netmeter.core.testing.golden.AndroidStringResources
import com.teckflame.netmeter.core.testing.golden.repositoryRoot
import com.teckflame.netmeter.core.testing.golden.resourceNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V0.7 step 10b (TC-V07-007 for C-01 and C-02, RISK-058; the proof behind `CorrelationDisplay.IN_SCREENS = true`):
 * every C finding renders completely in the App Security list (label and summary) and detail (summary, why, evidence
 * level, every evidence item and its source, what changed for C-01, what this doesn't show, every action); T shows
 * as "5 MB", never as bytes; no C-02 text says or implies listening, recording, spying, eavesdropping, or watching;
 * every correlation status that is not CHECKED has words, and none says "nothing found".
 */
class CorrelationTextsTest {
    private val strings =
        AndroidStringResources.parse(File(repositoryRoot(), "core/findingui/src/main/res/values/strings.xml"))
    private val names = resourceNames(R.string::class.java)
    private val pluralNames = resourceNames(R.plurals::class.java)
    private val correlated = CorrelationFixtures.scanned().flatMap { scanned ->
        scanned.findings.filter { it.isCorrelation() }.map { scanned to it }
    }

    @Test
    fun everyCorrelationFindingRendersInTheListAndTheDetail() {
        assertTrue("C-01 and C-02 occur", correlated.map { it.second.ruleId }.toSet() == setOf("R-02", "C-02"))
        correlated.forEach { (scanned, finding) ->
            val what = "${finding.ruleId} ${finding.explanation.summary.key}"
            // List row: label and summary.
            assertNotNull(what, finding.classification.labelRes())
            assertNotNull(what, finding.summaryText(scanned))
            // Detail.
            assertNotNull(what, finding.whyText())
            assertNotNull(what, finding.evidenceLevel.descriptionRes())
            assertNotNull(what, finding.doesNotProveText())
            if (finding.ruleId == "R-02") assertNotNull("C-01 says what changed", finding.whatChangedText())
            finding.evidence.forEach { item ->
                item.text(scanned).render()
                text(item.source.nameRes())
            }
            finding.explanation.recommendedActions.forEach { text(it.labelRes()) }
        }
    }

    @Test
    fun theThresholdShowsAsMegabytesNeverAsBytes() {
        correlated.forEach { (scanned, finding) ->
            val summary = requireNotNull(finding.summaryText(scanned)).render()
            // V0.96 UX-01: a no-break space keeps "5" and "MB" on one line.
            assertTrue(summary, "5 MB or more" in summary)
            assertFalse(summary, "5000000" in summary || "5,000,000" in summary)
        }
    }

    /** RISK-058 (V0.7 Plan §3.2, §12 TC-V07-007): the stems of the plan in every C-02 text, whole and as prefixes. */
    @Test
    fun noC02TextSaysOrImpliesListeningRecordingOrSpying() {
        val c02 = correlated.filter { it.second.ruleId == "C-02" }
        assertTrue(c02.isNotEmpty())
        val texts = c02.flatMap { (scanned, finding) ->
            val explanation = listOfNotNull(finding.summaryText(scanned), finding.whyText(), finding.doesNotProveText())
            explanation.map { it.render() } +
                finding.evidence.map { it.text(scanned).render() } +
                listOfNotNull(finding.evidenceLevel.descriptionRes()).map { text(it) }
        }.toSet()
        val offending = texts.filter { FORBIDDEN_STEMS.containsMatchIn(it) }
        assertEquals(emptyList<String>(), offending)
    }

    @Test
    fun everyStatusThatIsNotCheckedHasWordsAndNeverSaysNothingFound() {
        CorrelationStatus.entries.forEach { status ->
            val words = status.statusText(storedDays = 2)
            if (status == CorrelationStatus.CHECKED) {
                assertNull(words)
            } else {
                val rendered = requireNotNull(words) { "$status has no words" }.render()
                assertFalse(rendered, rendered.contains("nothing found", ignoreCase = true))
                assertFalse(rendered, rendered.contains("no findings", ignoreCase = true))
            }
        }
        val two = requireNotNull(CorrelationStatus.NOT_ENOUGH_HISTORY.statusText(2)).render()
        assertTrue(two, two.contains("(2 days so far)"))
        val one = requireNotNull(CorrelationStatus.NO_HISTORY.statusText(1)).render()
        assertTrue(one, one.contains("(1 day so far)"))
    }

    private fun Finding.isCorrelation(): Boolean = ruleId == "C-02" || explanation.whatChanged != null

    private fun UiText.render(): String = strings.render(
        names[id] ?: error("No resource name for $id"),
        args.map { arg ->
            when (arg) {
                TextArg.AppName -> "{App}"
                TextArg.InstallerName -> "{Installer}"
                is TextArg.Plain -> arg.value
                is TextArg.Text -> arg.text.render()
                is TextArg.Plural -> arg.plural.render()
            }
        },
    )

    private fun UiPlural.render(): String =
        strings.renderPlural(pluralNames[id] ?: error("No plurals name for $id"), count)

    private fun text(id: Int): String = strings.render(names[id] ?: error("No resource name for $id"))

    private companion object {
        /** Plan §12, TC-V07-007: the stems listen-, record-, spy- (spies, spied), eavesdrop-, watch-. */
        val FORBIDDEN_STEMS = Regex("""\b(listen|record|spy|spies|spied|eavesdrop|watch)""", RegexOption.IGNORE_CASE)
    }
}
