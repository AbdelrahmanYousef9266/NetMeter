package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture tests for CI gate 14, banned words (TC-V05-006; OD-044, NFR-TRUST-001, FR-PRIVACY-008). The fixtures in
 * `banned-words/` are test resources only. `strings.xml`: `clean/` passes; `banned/` (a phrase in a value) and
 * `banned-name/` (a word in a string name) fail. Kotlin: a banned form in a regular or raw string literal fails; the
 * same words only in comments, identifiers, and template expressions pass; a missing named file fails. Every form of
 * every word is checked in three casings (decided 2026-10-09).
 */
class BannedWordsVerificationTest {
    private fun fixture(path: String): String =
        requireNotNull(javaClass.getResource("/banned-words/$path")) { "Missing fixture $path" }.readText()

    private fun report(path: String, result: List<String>): List<String> {
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    private fun violations(path: String) = report(path, findBannedWords(path, fixture(path)))

    private fun kotlinViolations(path: String) = report(path, findBannedWordsInKotlin(path, fixture(path)))

    private fun strings(value: String, name: String = "text") =
        "<resources>\n    <string name=\"$name\">$value</string>\n</resources>\n"

    @Test
    fun cleanFixturePasses() {
        assertEquals(emptyList<String>(), violations("clean/strings.xml"))
    }

    @Test
    fun bannedPhraseAcrossALineBreakInMixedCaseFails() {
        assertEquals(listOf("banned/strings.xml:6: banned word: is safe (is safe)"), violations("banned/strings.xml"))
    }

    @Test
    fun bannedWordInAStringNameFails() {
        assertEquals(
            listOf("banned-name/strings.xml:4: banned word: threat (threat)"),
            violations("banned-name/strings.xml"),
        )
    }

    @Test
    fun everyFormOfEveryWordFailsInThreeCasings() {
        var checked = 0
        BANNED_WORD_FORMS.forEach { (word, forms) ->
            forms.forEach { form ->
                listOf(form, form.uppercase(), form.replaceFirstChar { it.uppercase() }).forEach { written ->
                    val result = findBannedWords("strings.xml", strings("This app $written, see more."))
                    val expected = listOf("strings.xml:2: banned word: $form ($word)")
                    assertEquals("'$written' must be reported", expected, result)
                    checked++
                }
            }
        }
        assertEquals(BANNED_WORD_FORMS.values.sumOf { it.size } * 3, checked)
    }

    @Test
    fun wholeWordsOnlyNoSubstrings() {
        val dangerous = findBannedWords("strings.xml", strings("dangerous"))
        assertEquals(listOf("strings.xml:2: banned word: dangerous (dangerous)"), dangerous)
        listOf(
            "Secure Folder",
            "Secure Folder is checked",
            "safety",
            "unprotected",
            "antivirus",
            "spyglass",
            "hackathon",
            "threatening",
            "attackers",
            "infection",
        ).forEach { text ->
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
    fun theListIsThePlansWithTheirForms() {
        assertEquals(16, BANNED_WORDS.size)
        assertTrue(BANNED_WORDS.containsAll(listOf("virus", "stalkerware", "is safe", "is secure", "protected")))
        BANNED_WORD_FORMS.forEach { (word, forms) -> assertTrue("$word lists itself", word in forms) }
    }

    @Test
    fun bannedFormInAKotlinLiteralFails() {
        assertEquals(
            listOf("kotlin/InLiteral.kt:5: banned word: is safe (is safe)"),
            kotlinViolations("kotlin/InLiteral.kt"),
        )
        assertEquals(
            listOf("kotlin/InRawLiteral.kt:6: banned word: threats (threat)"),
            kotlinViolations("kotlin/InRawLiteral.kt"),
        )
    }

    @Test
    fun kotlinCommentsIdentifiersAndTemplatesPass() {
        assertEquals(emptyList<String>(), kotlinViolations("kotlin/CommentsAndIdentifiersOnly.kt"))
    }

    @Test
    fun missingNamedKotlinFileFails() {
        val present = setOf("a/Present.kt")

        val result = missingKotlinTextFiles({ it in present }, listOf("a/Present.kt", "b/Moved.kt"))

        assertEquals(listOf("b/Moved.kt: named in gate 14's Kotlin file list but missing (moved or renamed?)"), result)
    }

    @Test
    fun theRealKotlinFileListNamesTheExportAndRuleFiles() {
        assertTrue(KOTLIN_TEXT_FILES.any { it.endsWith("/ExportUsageHistoryUseCase.kt") })
        assertTrue(KOTLIN_TEXT_FILES.any { it.endsWith("/Rules.kt") })
        assertTrue(KOTLIN_TEXT_FILES.any { it.endsWith("/RuleSupport.kt") })
    }
}
