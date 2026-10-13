package com.teckflame.netmeter.core.findingui

import android.content.res.Resources
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V07-022 (V0.7 steps 10a, 10b, 13b): the golden records of finding texts (`AppFindingTextsGoldenTest`,
 * `NetworkFindingTextsGoldenTest`, JVM) render strings from `strings.xml` as aapt2 compiles them. This test proves
 * that on a real Android (CI: API 29, 33, 36): every template the JVM reader produced (`assets/golden/
 * string-templates.txt`, checked by `FindingStringTemplatesTest`) equals this module's compiled resource in English.
 * A `name=text` line is a string (`getString(id)`); a `name#quantity=text` line (step 13b: the module's first plural,
 * `core_findingui_days_so_far`) is one quantity of a plural, compared unformatted (`getQuantityText` for a count in
 * that category) and formatted with that count (`getQuantityString(id, count, count)`). A name that is neither a
 * string nor a plural of this module fails.
 */
@RunWith(AndroidJUnit4::class)
class StringTemplatesTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resources: Resources = instrumentation.targetContext.resources
    private val strings = R.string::class.java.fields.associate { it.name to it.getInt(null) }
    private val plurals = R.plurals::class.java.fields.associate { it.name to it.getInt(null) }

    @Test
    fun everyTemplateOfTheJvmReaderEqualsAndroidsResource() {
        val lines = instrumentation.context.assets.open(TEMPLATES).bufferedReader().readLines()
            .filter { it.isNotEmpty() }
        assertTrue("templates listed", lines.size > MIN_TEMPLATES)
        val wrong = lines.mapNotNull { line ->
            val key = line.substringBefore("=")
            val expected = decode(line.substringAfter("="))
            if ("#" in key) pluralMismatch(key, expected) else stringMismatch(key, expected)
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun pluralLinesAreChecked() {
        val lines = instrumentation.context.assets.open(TEMPLATES).bufferedReader().readLines()
        listOf("one", "other").forEach { quantity ->
            assertTrue("$quantity listed", lines.any { it.startsWith("core_findingui_days_so_far#$quantity=") })
        }
    }

    private fun stringMismatch(name: String, expected: String): String? {
        val id = strings[name] ?: return "$name: no such resource"
        val actual = resources.getString(id)
        return "$name: expected <$expected> but Android has <$actual>".takeIf { actual != expected }
    }

    /**
     * [key] is `name#quantity`. Android picks the quantity from a count, so the count stands for its category in
     * English: one → 1, other → 2 (and, should the reader emit them, zero → 0, two → 2, few → 3, many → 11, which
     * English resolves to "other"; a mismatch then shows the resource doesn't use them as listed).
     */
    private fun pluralMismatch(key: String, expected: String): String? {
        val id = plurals[key.substringBefore("#")]
        val count = COUNTS[key.substringAfter("#")]
        return when {
            id == null -> "$key: no such resource"
            count == null -> "$key: unknown quantity"
            else -> quantityMismatch(key, expected, id, count)
        }
    }

    /** One quantity of plural [id] for [count]: Android's unformatted and formatted text against [expected]. */
    private fun quantityMismatch(key: String, expected: String, id: Int, count: Int): String? {
        val raw = resources.getQuantityText(id, count).toString()
        val formatted = resources.getQuantityString(id, count, count)
        val expectedFormatted = String.format(resources.configuration.locales[0], expected, count)
        return when {
            raw != expected -> "$key: expected <$expected> but Android has <$raw> for $count"
            formatted != expectedFormatted -> "$key: formatted <$expectedFormatted> but Android has <$formatted>"
            else -> null
        }
    }

    /** The list's escaping undone: `\n` is a line break, `\\` a backslash. */
    private fun decode(text: String): String = buildString {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                append(if (text[i + 1] == 'n') '\n' else text[i + 1])
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }

    private companion object {
        const val TEMPLATES = "golden/string-templates.txt"
        const val MIN_TEMPLATES = 10
        val COUNTS = mapOf("zero" to 0, "one" to 1, "two" to 2, "few" to 3, "many" to 11, "other" to 2)
    }
}
