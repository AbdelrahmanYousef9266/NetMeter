package com.teckflame.netmeter.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V0.7 step 7, requirements 6 and 7: `:core:detection` holds no Android code, no user-facing text, and no logging, so
 * no subject identifier (a package name) can ever be written to a log. Checked on the module's own main sources; the
 * pure-JVM gate (`PURE_JVM_MODULES`) and the JVM API-level gate check the build side.
 */
class EngineHygieneTest {
    private val sources: List<File> by lazy {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "core/detection/src/main/kotlin") }
            .first { it.isDirectory }
        root.walkTopDown().filter { it.extension == "kt" }.toList()
    }

    @Test
    fun noAndroidImportsNoTextResourcesAndNoLogging() {
        assertTrue("main sources found", sources.size >= 6)
        val offending = sources.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                FORBIDDEN.firstOrNull { it.containsMatchIn(line) }?.let { "${file.name}:${index + 1}: ${line.trim()}" }
            }
        }
        assertEquals(emptyList<String>(), offending)
    }

    private companion object {
        val FORBIDDEN = listOf(
            Regex("""^import android\."""),
            Regex("""^import androidx\."""),
            Regex("""\bR\.string\b"""),
            Regex("""\bprintln\("""),
            Regex("""\bSystem\.(out|err)\b"""),
            Regex("""\bLog\.[a-z]\("""),
            Regex("""\b(java\.util\.logging|Logger)\b"""),
            Regex("""\bprintStackTrace\("""),
        )
    }
}
