package com.teckflame.netmeter.core.findingui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V07-022 (V0.7 steps 10a, 10b): the golden records of finding texts (`AppFindingTextsGoldenTest`,
 * `NetworkFindingTextsGoldenTest`, JVM) render strings from `strings.xml` as aapt2 compiles them. This test proves
 * that on a real Android (CI: API 29, 33, 36): every template the JVM reader produced (`assets/golden/
 * string-templates.txt`, checked by `FindingStringTemplatesTest`) equals this module's compiled resource, as
 * `getString(id)` returns it in English. Moved from `:feature:appsecurity` in step 10b. (This module has no plurals.)
 */
@RunWith(AndroidJUnit4::class)
class StringTemplatesTest {
    @Test
    fun everyTemplateOfTheJvmReaderEqualsAndroidsResource() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resources = instrumentation.targetContext.resources
        val lines = instrumentation.context.assets.open(TEMPLATES).bufferedReader().readLines()
            .filter { it.isNotEmpty() }
        assertTrue("templates listed", lines.size > MIN_TEMPLATES)
        val ids = R.string::class.java.fields.associate { it.name to it.getInt(null) }
        val wrong = lines.mapNotNull { line ->
            val name = line.substringBefore("=")
            val expected = decode(line.substringAfter("="))
            val actual = resources.getString(ids[name] ?: return@mapNotNull "$name: no such resource")
            "$name: expected <$expected> but Android has <$actual>".takeIf { actual != expected }
        }
        assertEquals(emptyList<String>(), wrong)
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
    }
}
