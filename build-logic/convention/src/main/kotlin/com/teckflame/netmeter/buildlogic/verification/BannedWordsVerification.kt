package com.teckflame.netmeter.buildlogic.verification

/**
 * CI gate 14 (OD-044, NFR-TRUST-001, FR-PRIVACY-008; Testing Strategy §5; V0.5 Plan §4.3): words and phrases that
 * no user-facing text may contain. The keys are the plan's 16 words and phrases plus V0.7's 5 (RISK-058); each maps to the explicit list of
 * its real English forms (plural, -ed, -ing, -ly), derived nouns and verbs, and contractions with both the straight
 * (') and the curly (’) apostrophe, all also banned (decided 2026-10-09, steps 6b and 6c). No stemming, prefix, or
 * substring matching: only these exact forms, as whole words. Hard-coded, like INTERNET in the manifest check, so it
 * cannot be weakened by editing a configuration file. **No exceptions:** there is no allowlist, suppression comment,
 * or baseline; a text that trips the gate is reworded.
 */
val BANNED_WORD_FORMS: Map<String, List<String>> = linkedMapOf(
    "virus" to listOf("virus", "viruses"),
    "malware" to listOf("malware"),
    "spyware" to listOf("spyware"),
    "stalkerware" to listOf("stalkerware"),
    "infected" to listOf("infect", "infects", "infected", "infecting", "infection", "infections"),
    "hacked" to listOf("hack", "hacks", "hacked", "hacking"),
    "hacker" to listOf("hacker", "hackers"),
    "spying" to listOf("spy", "spies", "spied", "spying"),
    "threat" to listOf("threat", "threats", "threaten", "threatens", "threatened", "threatening"),
    "dangerous" to listOf("dangerous", "dangerously"),
    "danger" to listOf("danger", "dangers"),
    "attack" to listOf("attack", "attacks", "attacked", "attacking", "attacker", "attackers"),
    "compromised" to listOf("compromise", "compromises", "compromised", "compromising"),
    "is safe" to listOf(
        "is safe",
        "are safe",
        "it's safe",
        "it’s safe",
        "that's safe",
        "that’s safe",
        "they're safe",
        "they’re safe",
        "you're safe",
        "you’re safe",
    ),
    "is secure" to listOf(
        "is secure",
        "are secure",
        "it's secure",
        "it’s secure",
        "that's secure",
        "that’s secure",
        "they're secure",
        "they’re secure",
        "you're secure",
        "you’re secure",
    ),
    "protected" to listOf("protect", "protects", "protected", "protecting"),
    // V0.7 step 10 (RISK-058, V0.7 Plan §10): no text may say or imply that an app records, listens, or watches.
    // Not the bare words "record" or "listen" ("as recorded by Android" is an approved About text).
    "is recording" to listOf(
        "is recording",
        "are recording",
        "was recording",
        "were recording",
        "it's recording",
        "it’s recording",
    ),
    "is listening" to listOf(
        "is listening",
        "are listening",
        "was listening",
        "were listening",
        "it's listening",
        "it’s listening",
    ),
    "is watching" to listOf("is watching", "are watching", "was watching", "were watching"),
    "eavesdrop" to listOf("eavesdrop", "eavesdrops", "eavesdropped", "eavesdropping"),
    "wiretap" to listOf("wiretap", "wiretaps", "wiretapped", "wiretapping"),
)

/** The plan's 16 words and phrases and V0.7's 5 (the keys of [BANNED_WORD_FORMS]). */
val BANNED_WORDS: List<String> = BANNED_WORD_FORMS.keys.toList()

/**
 * Kotlin files that hold user-facing text or explanation keys (decided 2026-10-09, option a): their string literals
 * are checked like `strings.xml`. Paths are relative to the repository root. **A named file that is missing fails the
 * gate**, so a moved or renamed file must be updated here. New user-facing Kotlin text must be added to this list
 * (Definition of Done, change level).
 */
val KOTLIN_TEXT_FILES: List<String> = listOf(
    // CSV export: the header row and the "Whole device" label (FR-TRAFFIC-008).
    "core/domain/src/main/kotlin/com/teckflame/netmeter/core/domain/usecase/ExportUsageHistoryUseCase.kt",
    // App-security rules R-01..R-09: rule ids and explanation argument values (FR-APPSEC-003).
    "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/appsecurity/Rules.kt",
    // Explanation keys (`appsec_<rule>_summary`, why and does-not-prove keys) used by every finding (FR-DETECT-007).
    "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/appsecurity/RuleSupport.kt",
    // Network-security rules NS-01..NS-04: rule ids, explanation keys, evidence detail values (V0.6 step 5, OD-058;
    // moved to :core:detection in V0.7 step 6).
    "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/networksecurity/NetworkSecurityRules.kt",
    // Correlation rules C-01, C-02: rule ids, explanation keys, argument names, evidence details (V0.7 step 8).
    "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/correlation/CorrelationRules.kt",
    // Baseline rule B-01: rule id, explanation keys, evidence detail values (V0.9 step 5; added in step 9).
    "core/detection/src/main/kotlin/com/teckflame/netmeter/core/detection/baseline/BaselineRuleSet.kt",
    // The export file name suggested in Android's file picker (`netmeter-usage-history-<date>.csv`, OD-035).
    "feature/traffic/src/main/kotlin/com/teckflame/netmeter/feature/traffic/HistoryExport.kt",
    // App findings: explanation keys and argument values mapped to string resources (V0.5 step 10, UI-SCR-030/031;
    // moved from :feature:appsecurity to :core:findingui in V0.7 step 10, with C-01/C-02).
    "core/findingui/src/main/kotlin/com/teckflame/netmeter/core/findingui/app/ExplanationText.kt",
    "core/findingui/src/main/kotlin/com/teckflame/netmeter/core/findingui/app/AccessText.kt",
    // Correlation findings C-01, C-02: their explanation keys mapped to string resources (V0.7 step 10).
    "core/findingui/src/main/kotlin/com/teckflame/netmeter/core/findingui/app/CorrelationText.kt",
    // The baseline's learning lines and the Reset dialog mapped to string resources (V0.9 step 8; added in step 9).
    "core/findingui/src/main/kotlin/com/teckflame/netmeter/core/findingui/app/BaselineText.kt",
    // Network findings: explanation keys and values mapped to string resources (V0.6 step 7; moved from
    // :feature:networksecurity in V0.7 step 10).
    "core/findingui/src/main/kotlin/com/teckflame/netmeter/core/findingui/network/NetworkFindingText.kt",
    // Network Security: the screen's facts (security type, sign-in, Private DNS, proxy) mapped to string resources.
    "feature/networksecurity/src/main/kotlin/com/teckflame/netmeter/feature/networksecurity/NetworkSecurityText.kt",
)

/**
 * One violation per banned form in a `strings.xml` [content], as `path:line: banned word: <form> (<plan word>)`.
 * Matching is case-insensitive and whole-word: a word boundary is anything that is not a letter or a digit, so
 * `threat` matches "Threat." and `_threat_` in a resource name, and `spy` does not match "spyglass"; the words of a
 * phrase may be separated by any whitespace, including a line break. String names and values are checked; XML
 * comments (developer notes, never shown) are not. Escaped apostrophes are read as apostrophes ([xmlApostrophes]).
 */
fun findBannedWords(path: String, content: String): List<String> =
    findBannedForms(path, xmlApostrophes(withoutXmlComments(content)))

/**
 * [xml] with Android's escaped apostrophe (`\'`) and the XML apostrophe references read as apostrophes, so a
 * contraction such as `it\'s safe` in `strings.xml` matches "it's safe". Line breaks are unchanged.
 */
internal fun xmlApostrophes(xml: String): String = xml
    .replace("\\'", "'")
    .replace("&apos;", "'")
    .replace("&#39;", "'")
    .replace("&#x27;", "'")
    .replace("&#8217;", "’")
    .replace("&#x2019;", "’")

/**
 * The same check on the **string literals** of a Kotlin [source] (one of [KOTLIN_TEXT_FILES]): comments,
 * identifiers, and template expressions (`$name`, `${…}`) are not checked; literal text is, in regular and raw
 * strings. Line numbers are kept.
 */
fun findBannedWordsInKotlin(path: String, source: String): List<String> =
    findBannedForms(path, kotlinStringLiteralsOnly(source))

/** The named Kotlin text files that do not exist (each fails the gate). */
fun missingKotlinTextFiles(exists: (String) -> Boolean, files: List<String> = KOTLIN_TEXT_FILES): List<String> =
    files.filterNot(exists).map { "$it: named in gate 14's Kotlin file list but missing (moved or renamed?)" }

private fun findBannedForms(path: String, text: String): List<String> {
    val lineStarts = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
    return BANNED_WORD_FORMS.flatMap { (word, forms) ->
        forms.flatMap { form ->
            bannedPattern(form).findAll(text).map { match ->
                val line = lineStarts.indexOfLast { it <= match.range.first } + 1
                line to "$path:$line: banned word: $form ($word)"
            }
        }
    }.sortedBy { it.first }.map { it.second }
}

private fun bannedPattern(form: String): Regex {
    val body = form.split(" ").joinToString("\\s+") { Regex.escape(it) }
    return Regex("(?<![\\p{L}\\p{N}])$body(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
}

/** [xml] with every `<!-- ... -->` comment replaced by spaces, line breaks kept so line numbers stay right. */
internal fun withoutXmlComments(xml: String): String = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    .replace(xml) { match -> match.value.map { if (it == '\n') '\n' else ' ' }.joinToString("") }

/**
 * Only the literal text of the string literals in a Kotlin [source]; everything else (code, comments, character
 * literals, quotes, escape sequences, and template expressions) becomes spaces, and line breaks are kept.
 */
internal fun kotlinStringLiteralsOnly(source: String): String = LiteralMasker(withoutComments(source)).run()

private class LiteralMasker(private val code: String) {
    private val out = StringBuilder(code.length)
    private var i = 0

    fun run(): String {
        while (i < code.length) {
            when {
                code.startsWith(RAW_QUOTES, i) -> string(RAW_QUOTES)
                code[i] == '"' -> string("\"")
                code[i] == '\'' -> charLiteral()
                else -> mask(1)
            }
        }
        return out.toString()
    }

    /** A string literal from its opening [quote]: literal text kept, everything else masked. */
    private fun string(quote: String) {
        mask(quote.length)
        while (i < code.length && !code.startsWith(quote, i)) {
            when {
                quote == "\"" && code[i] == '\\' -> escape()
                code.startsWith("\${", i) -> template()
                code[i] == '$' && code.getOrNull(i + 1)?.isJavaIdentifierStart() == true -> {
                    mask(1)
                    while (i < code.length && code[i].isJavaIdentifierPart()) mask(1)
                }
                else -> keep()
            }
        }
        mask(quote.length)
    }

    /** An escape sequence: an apostrophe (`\'`, `\u0027`, `\u2019`) is kept as one, anything else is masked. */
    private fun escape() {
        val apostrophe = APOSTROPHE_ESCAPES.entries.firstOrNull { code.startsWith(it.key, i) }
        if (apostrophe == null) {
            mask(2)
        } else {
            out.append(apostrophe.value)
            i += apostrophe.key.length
        }
    }

    /** `${ … }` inside a string: code, masked up to the matching brace. */
    private fun template() {
        mask(2)
        var depth = 1
        while (i < code.length && depth > 0) {
            if (code[i] == '{') depth++
            if (code[i] == '}') depth--
            mask(1)
        }
    }

    private fun charLiteral() {
        mask(1)
        while (i < code.length && code[i] != '\'') mask(if (code[i] == '\\') 2 else 1)
        mask(1)
    }

    private fun keep() {
        out.append(code[i])
        i++
    }

    private fun mask(count: Int) {
        repeat(count) {
            if (i < code.length) {
                out.append(if (code[i] == '\n') '\n' else ' ')
                i++
            }
        }
    }

    private companion object {
        const val RAW_QUOTES = "\"\"\""
        val APOSTROPHE_ESCAPES = mapOf("\\'" to "'", "\\u0027" to "'", "\\u2019" to "’")
    }
}
