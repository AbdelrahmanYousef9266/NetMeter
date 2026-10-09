package com.teckflame.netmeter.buildlogic.verification

/**
 * CI gate 14 (OD-044, NFR-TRUST-001, FR-PRIVACY-008; Testing Strategy §5; V0.5 Plan §4.3): words and phrases that
 * no user-facing text may contain. The list is the plan's, hard-coded like INTERNET in the manifest check so it
 * cannot be weakened by editing a configuration file. **No exceptions:** there is no allowlist, suppression
 * comment, or baseline; a text that trips the gate is reworded.
 */
val BANNED_WORDS: List<String> = listOf(
    "virus",
    "malware",
    "spyware",
    "stalkerware",
    "infected",
    "hacked",
    "hacker",
    "spying",
    "threat",
    "dangerous",
    "danger",
    "attack",
    "compromised",
    "is safe",
    "is secure",
    "protected",
)

/**
 * One violation per banned word or phrase in a `strings.xml` [content], as `path:line: banned word: <word>`.
 * Matching is case-insensitive and whole-word: a word boundary is anything that is not a letter or a digit, so
 * `threat` matches "Threat." and `_threat_` in a resource name but not "threats"; the words of a phrase may be
 * separated by any whitespace, including a line break. String names and values are checked; XML comments
 * (developer notes, never shown) are not.
 */
fun findBannedWords(path: String, content: String): List<String> {
    val text = withoutXmlComments(content)
    val lineStarts = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
    return BANNED_WORDS.flatMap { word ->
        bannedPattern(word).findAll(text).map { match ->
            val line = lineStarts.indexOfLast { it <= match.range.first } + 1
            line to "$path:$line: banned word: $word"
        }
    }.sortedBy { it.first }.map { it.second }
}

private fun bannedPattern(word: String): Regex {
    val body = word.split(" ").joinToString("\\s+") { Regex.escape(it) }
    return Regex("(?<![\\p{L}\\p{N}])$body(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
}

/** [xml] with every `<!-- ... -->` comment replaced by spaces, line breaks kept so line numbers stay right. */
internal fun withoutXmlComments(xml: String): String = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    .replace(xml) { match -> match.value.map { if (it == '\n') '\n' else ' ' }.joinToString("") }
