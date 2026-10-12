package com.teckflame.netmeter.feature.appsecurity

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TC-V07-022 (V0.7 step 10a): the golden record of finding texts (`FindingTextsGoldenTest`, JVM) renders strings
 * from `strings.xml` as aapt2 compiles them. This test proves that on a real Android (CI: API 29, 33, 36): every
 * template the JVM reader produced (`assets/golden/string-templates.txt`, recorded with the golden record) equals
 * this module's compiled resource, as `getString(id)` (and `getQuantityText` for plurals) returns it in English.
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
        val pluralIds = R.plurals::class.java.fields.associate { it.name to it.getInt(null) }
        val wrong = lines.mapNotNull { line ->
            val name = line.substringBefore("=")
            val expected = decode(line.substringAfter("="))
            val actual = if ("#" in name) {
                val (plural, quantity) = name.split("#")
                val id = pluralIds[plural] ?: return@mapNotNull "$name: no such resource"
                resources.getQuantityText(id, if (quantity == "one") 1 else 2).toString()
            } else {
                resources.getString(ids[name] ?: return@mapNotNull "$name: no such resource")
            }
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
