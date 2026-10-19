package com.teckflame.netmeter.core.findingui

import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.TextKey
import com.teckflame.netmeter.core.findingui.app.TextArg
import com.teckflame.netmeter.core.findingui.app.UiPlural
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.findingui.app.descriptionRes
import com.teckflame.netmeter.core.findingui.app.doesNotProveText
import com.teckflame.netmeter.core.findingui.app.labelRes
import com.teckflame.netmeter.core.findingui.app.nameRes
import com.teckflame.netmeter.core.findingui.app.showsSafetyNote
import com.teckflame.netmeter.core.findingui.app.summaryText
import com.teckflame.netmeter.core.findingui.app.text
import com.teckflame.netmeter.core.findingui.app.titleKey
import com.teckflame.netmeter.core.findingui.app.titleText
import com.teckflame.netmeter.core.findingui.app.whatChangedText
import com.teckflame.netmeter.core.findingui.app.whyText
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData
import com.teckflame.netmeter.core.testing.golden.AndroidStringResources
import com.teckflame.netmeter.core.testing.golden.recordOrCompare
import com.teckflame.netmeter.core.testing.golden.repositoryRoot
import com.teckflame.netmeter.core.testing.golden.resourceNames
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * TC-V07-022 (V0.7 Plan §13 step 10, OD-074; RISK-059): the English text App Security shows for every explanation
 * key and argument combination of rules R-01..R-09. Recorded in `:feature:appsecurity` **before** the strings moved
 * (step 10a) and moved here with `git mv` in step 10b: the same record comes out byte for byte from this module's
 * strings and mapping (the moved text is identical). Step 10b only **added** lines: the C-01 and C-02 findings of
 * `CorrelationFixtures` (and their "what changed" and evidence-level lines); the record also covers every C key of
 * `correlation-outputs.txt`. V0.9 step 8 only **added** lines: the B-01 finding of `BaselineFixtures` (its keys,
 * evidence, and the new action), covering every key of `baseline-outputs.txt`.
 *
 * Inputs: the app fixtures of `RuleOutputSnapshotTest` (sets A–E, the same install sources), through the real rules
 * (`TestFindingRules`), rendered by this module's own mapping (`summaryText`, `whyText`, `doesNotProveText`,
 * `labelRes`, `text`, `nameRes`) exactly as the screens call it; the app's name is `{App}`, an installer's name
 * `{Installer}`, an evidence time `{checked}`. Strings are read from `strings.xml` as aapt2 compiles them
 * (`AndroidStringResources`); the instrumented `StringTemplatesTest` proves on CI that each template equals Android's.
 *
 * One line per field and key: `appsecurity | <field> | <key>{args} | <text>` (the `app` argument, a package name, is
 * left out of the key), sorted, LF. A key that would render two different texts fails. The record covers every
 * summary, why, does-not-prove key and argument combination and every action of the R rules in `rule-outputs.txt`.
 *
 * **Recording** (only to add lines, never in CI; prove with a diff that no existing line changed):
 * `./gradlew :core:findingui:testDebugUnitTest --tests "*FindingTextsGoldenTest" "-Pnetmeter.recordFindingTexts=true"`.
 */
class AppFindingTextsGoldenTest {
    private val strings = AndroidStringResources.parse(File(MODULE, "src/main/res/values/strings.xml"))
    private val names = resourceNames(R.string::class.java)
    private val pluralNames = resourceNames(R.plurals::class.java)

    @Test
    fun findingTextsMatchTheRecord() {
        recordOrCompare(File(MODULE, RECORD), lines().map { (key, text) -> "$key | $text" }, PROPERTY)
    }

    @Test
    fun theRecordCoversEveryKeyOfTheRuleSnapshot() {
        val keys = lines().keys.map { it.substringBefore("#") }.toSet()
        val expected = ruleSnapshotKeys() + correlationSnapshotKeys() + baselineSnapshotKeys()
        assertTrue("rule-outputs.txt has R-rule keys", expected.size > 20)
        assertTrue("correlation-outputs.txt has C keys", expected.any { "corr_c02_summary_both" in it })
        assertEquals("keys of rule-outputs.txt without text", emptySet<String>(), expected - keys)
    }

    /** Every rendered field, by `appsecurity | field | key`; fails if one key would show two texts. */
    private fun lines(): Map<String, String> {
        val rendered = mutableMapOf<String, MutableSet<String>>()
        fun add(field: String, key: String, text: String) {
            rendered.getOrPut("appsecurity | $field | $key") { mutableSetOf() } += text
        }
        (fixtures() + CorrelationFixtures.scanned() + BaselineFixtures.scanned()).forEach { scanned ->
            scanned.findings.forEach { finding -> render(scanned, finding, ::add) }
        }
        val ambiguous = rendered.filterValues { it.size > 1 }
        assertEquals("one text per key", emptyMap<String, Set<String>>(), ambiguous)
        return rendered.mapValues { it.value.single() }.toSortedMap()
    }

    /** Every line of [finding] about [scanned], as the list row and the detail screen show it. */
    private fun render(scanned: ScannedApp, finding: Finding, add: (String, String, String) -> Unit) {
        val explanation = finding.explanation
        // V0.95 step 8: the title, by summary key (and R-09's kind), as the row and the detail show it.
        add("title", finding.titleKey(), finding.titleText()?.render() ?: NO_TEXT)
        add("summary", explanation.summary.label(), finding.summaryText(scanned)?.render() ?: NO_TEXT)
        add("why", finding.whyLabel(), finding.whyText()?.render() ?: NO_TEXT)
        add(
            "doesNotProve",
            explanation.whatThisDoesNotProve?.label() ?: "-",
            finding.doesNotProveText()?.render() ?: NO_TEXT,
        )
        val label = finding.classification.labelRes()?.let { text(it) } ?: NO_TEXT
        add("label", finding.classification.name, label)
        explanation.recommendedActions.forEach { add("action", it.name, text(it.labelRes())) }
        val level = finding.evidenceLevel
        level.descriptionRes()?.let { add("evidenceLevel", level.name, text(it)) }
        explanation.whatChanged?.let {
            add("whatChanged", it.label(), finding.whatChangedText()?.render() ?: NO_TEXT)
        }
        if (finding.showsSafetyNote) {
            add("safetyNote", finding.ruleId, text(R.string.feature_appsecurity_safety_note))
        }
        finding.evidence.forEach { item ->
            val detail = item.detail.toSortedMap().entries
                .joinToString(",", "{", "}") { "${it.key}=${it.value}" }
            add("evidence", "${item.kind}$detail", item.text(scanned).render())
            val source = text(item.source.nameRes())
            add("evidenceSource", item.source.name, source)
            val from = text(R.string.feature_appsecurity_evidence_from, source, CHECKED)
            add("evidenceFrom", item.source.name, from)
        }
    }

    /** The summary, why, and does-not-prove keys (without `app`) and the actions of every R line of the snapshot. */
    private fun ruleSnapshotKeys(): Set<String> {
        val snapshot = File(repositoryRoot(), "core/detection/src/test/resources/snapshot/rule-outputs.txt")
        return snapshot.readLines().filter { it.contains(" | rule=R-") }.flatMap { line ->
            val fields = line.split(" | ").filter { "=" in it }
                .associate { it.substringBefore("=") to it.substringAfter("=") }
            listOf("summary", "why", "doesNotProve").map { "appsecurity | $it | ${withoutApp(fields.getValue(it))}" } +
                fields.getValue("actions").split(",").map { "appsecurity | action | $it" }
        }.toSet()
    }

    /** V0.7 step 10b: the summary, why, does-not-prove, and what-changed keys and actions of the C-rule snapshot. */
    private fun correlationSnapshotKeys(): Set<String> {
        val snapshot = File(repositoryRoot(), "core/detection/src/test/resources/snapshot/correlation-outputs.txt")
        return snapshot.readLines().filter { it.contains(" | rule=") }.flatMap { line ->
            val fields = line.split(" | ").filter { "=" in it }
                .associate { it.substringBefore("=") to it.substringAfter("=") }
            listOf("summary", "why", "doesNotProve", "whatChanged").filter { fields.getValue(it) != "-" }
                .map { "appsecurity | $it | ${withoutApp(fields.getValue(it))}" } +
                fields.getValue("actions").split(",").map { "appsecurity | action | $it" }
        }.toSet()
    }

    /** V0.9 step 8: the summary, why, and does-not-prove keys and actions of the B-01 record. */
    private fun baselineSnapshotKeys(): Set<String> {
        val snapshot = File(repositoryRoot(), "core/detection/src/test/resources/snapshot/baseline-outputs.txt")
        return snapshot.readLines().filter { it.contains(" | rule=") }.flatMap { line ->
            val fields = line.split(" | ").filter { "=" in it }
                .associate { it.substringBefore("=") to it.substringAfter("=") }
            listOf("summary", "why", "doesNotProve").map { "appsecurity | $it | ${withoutApp(fields.getValue(it))}" } +
                fields.getValue("actions").split(",").map { "appsecurity | action | $it" }
        }.toSet()
    }

    private fun withoutApp(key: String): String {
        val name = key.substringBefore("{")
        val args = key.substringAfter("{").removeSuffix("}").split(",")
            .filter { it.isNotEmpty() && !it.startsWith("app=") }
        return "$name{${args.joinToString(",")}}"
    }

    /**
     * The why key; for C-02 with the capability its text names (V0.7 step 12b: one text per capability, chosen by the
     * summary key, as the rule's why key has no capability argument), so each record line keeps one text.
     */
    private fun Finding.whyLabel(): String {
        val label = explanation.whyClassified.label()
        return if (explanation.whyClassified.key == "corr_c02_why") {
            "$label#${explanation.summary.key.substringAfterLast('_')}"
        } else {
            label
        }
    }

    private fun TextKey.label(): String = key + args.filterKeys { it != "app" }.toSortedMap().entries
        .joinToString(",", "{", "}") { "${it.key}=${it.value}" }

    private fun UiText.render(): String = strings.render(
        names[id] ?: error("No resource name for $id"),
        args.map { arg ->
            when (arg) {
                TextArg.AppName -> APP
                TextArg.InstallerName -> INSTALLER
                is TextArg.Plain -> arg.value
                is TextArg.Text -> arg.text.render()
                is TextArg.Plural -> arg.plural.render()
            }
        },
    )

    private fun UiPlural.render(): String =
        strings.renderPlural(pluralNames[id] ?: error("No plurals name for $id"), count)

    private fun text(id: Int, vararg args: String): String = strings.render(names.getValue(id), args.toList())

    /** The app fixtures of `RuleOutputSnapshotTest` (sets A–E), each with its findings. */
    private fun fixtures(): List<ScannedApp> {
        val specs = mutableListOf<Spec>()
        for (preinstalled in BOOLEANS) {
            for (category in InstallSourceCategory.entries) {
                for (mask in 0 until (1 shl RULE_ACCESSES.size)) {
                    val on = RULE_ACCESSES.filterIndexed { bit, _ -> mask and (1 shl bit) != 0 }
                    specs += Spec(preinstalled, category, on.associateWith { AccessState.ON })
                }
            }
        }
        for (access in SpecialAccess.entries) {
            for (state in AccessState.entries) {
                for (preinstalled in BOOLEANS) {
                    for (category in listOf(InstallSourceCategory.SIDELOADED, InstallSourceCategory.APP_STORE)) {
                        specs += Spec(preinstalled, category, mapOf(access to state))
                    }
                }
            }
        }
        for (preinstalled in BOOLEANS) {
            TARGET_SDKS.forEach { specs += Spec(preinstalled, targetSdk = it) }
            BOOLEANS.forEach { specs += Spec(preinstalled, debuggable = it) }
            MONITORING_VALUES.forEach { specs += Spec(preinstalled, monitoring = it) }
        }
        return specs.mapIndexed { index, spec -> spec.scanned("test.app.%03d".format(index)) }
    }

    private data class Spec(
        val preinstalled: Boolean,
        val category: InstallSourceCategory = InstallSourceCategory.APP_STORE,
        val states: Map<SpecialAccess, AccessState> = emptyMap(),
        val targetSdk: Int = DEFAULT_TARGET_SDK,
        val debuggable: Boolean = false,
        val monitoring: String? = null,
    ) {
        fun scanned(packageName: String): ScannedApp {
            val app = AppSecurityTestData.app(
                packageName = packageName,
                preinstalled = preinstalled,
                installer = AppSecurityTestData.noInstaller,
                targetSdk = targetSdk,
                debuggable = debuggable,
                specialAccess = SpecialAccess.entries.associateWith { states[it] ?: AccessState.OFF },
                monitoringTool = monitoring,
            )
            val source = InstallSource(category, INSTALLERS[category])
            return ScannedApp(app, source, TestFindingRules.app.evaluate(app, source, AppSecurityTestData.scanTime))
        }
    }

    private companion object {
        val MODULE: File = File(repositoryRoot(), "core/findingui")
        const val RECORD = "src/test/resources/golden/appsecurity-finding-texts.txt"
        const val PROPERTY = "netmeter.recordFindingTexts"
        const val APP = "{App}"
        const val INSTALLER = "{Installer}"
        const val CHECKED = "{checked}"
        const val NO_TEXT = "<NO TEXT>"
        const val DEFAULT_TARGET_SDK = 35

        val BOOLEANS = listOf(false, true)
        val RULE_ACCESSES = listOf(
            SpecialAccess.ACCESSIBILITY,
            SpecialAccess.NOTIFICATION_ACCESS,
            SpecialAccess.DEVICE_ADMIN,
            SpecialAccess.INSTALL_UNKNOWN_APPS,
        )
        val TARGET_SDKS = listOf(1, 21, 22, 23, 24, 28, 29, 35, 36)
        val MONITORING_VALUES = listOf(null, "", " ", "child_monitoring", "enterprise_management", "other_value")
        val INSTALLERS = mapOf(
            InstallSourceCategory.APP_STORE to "test.installer.store",
            InstallSourceCategory.PREINSTALLED_OR_OEM to "test.installer.oem",
            InstallSourceCategory.WEB_APP to "test.installer.browser",
            InstallSourceCategory.SIDELOADED to "test.installer.files",
        )
    }
}
