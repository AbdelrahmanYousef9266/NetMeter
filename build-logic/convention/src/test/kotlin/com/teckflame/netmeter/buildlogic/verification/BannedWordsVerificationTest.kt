package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture tests for CI gate 14, banned words (TC-V05-006; OD-044, NFR-TRUST-001, FR-PRIVACY-008). The fixtures in
 * `banned-words/` are test resources only: `clean/` must pass; `banned/` (a phrase in a value) and `banned-name/` (a
 * word in a string name) must fail. Every word of [BANNED_WORDS] is also checked on its own, in upper case too.
 */
class BannedWordsVerificationTest {
    private fun fixture(path: String): String =
        requireNotNull(javaClass.getResource("/banned-words/$path")) { "Missing fixture $path" }.readText()

    private fun violations(path: String): List<String> {
        val result = findBannedWords(path, fixture(path))
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    private fun strings(value: String, name: String = "text") =
        "<resources>\n    <string name=\"$name\">$value</string>\n</resources>\n"

    @Test
    fun cleanFixturePasses() {
        assertEquals(emptyList<String>(), violations("clean/strings.xml"))
    }

    @Test
    fun bannedPhraseAcrossALineBreakInMixedCaseFails() {
        assertEquals(listOf("banned/strings.xml:6: banned word: is safe"), violations("banned/strings.xml"))
    }

    @Test
    fun bannedWordInAStringNameFails() {
        assertEquals(listOf("banned-name/strings.xml:4: banned word: threat"), violations("banned-name/strings.xml"))
    }

    @Test
    fun everyBannedWordFailsInAnyCase() {
        BANNED_WORDS.forEach { word ->
            listOf(word, word.uppercase(), word.replaceFirstChar { it.uppercase() }).forEach { written ->
                val result = findBannedWords("strings.xml", strings("This app $written, see more."))
                assertEquals("'$written' must be reported", listOf("strings.xml:2: banned word: $word"), result)
            }
        }
    }

    @Test
    fun wholeWordsOnly() {
        // "danger" does not match inside "dangerous" twice, and no banned word matches inside another word.
        val dangerous = findBannedWords("strings.xml", strings("dangerous"))
        assertEquals(listOf("strings.xml:2: banned word: dangerous"), dangerous)
        listOf("unprotectedness", "Secure Folder", "safety", "antivirusless", "spyingly").forEach { text ->
            assertTrue(text, findBannedWords("strings.xml", strings(text)).isEmpty())
        }
    }

    @Test
    fun xmlCommentsAreNotChecked() {
        val xml = "<resources>\n    <!-- threat, virus, is safe -->\n" +
            "    <string name=\"a\">Fine.</string>\n</resources>\n"

        assertEquals(emptyList<String>(), findBannedWords("strings.xml", xml))
    }

    @Test
    fun theListIsThePlans() {
        assertEquals(16, BANNED_WORDS.size)
        assertTrue(BANNED_WORDS.containsAll(listOf("virus", "stalkerware", "is safe", "is secure", "protected")))
    }
}
