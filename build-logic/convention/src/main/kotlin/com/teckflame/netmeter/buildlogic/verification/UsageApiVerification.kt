package com.teckflame.netmeter.buildlogic.verification

/**
 * PRIV-CTRL-012 (ADR-0013): NetMeter uses Usage Access for network data usage (`NetworkStatsManager`) only and
 * never reads which apps were opened or when. Production code must not reference these names, whether as a type,
 * a method call, a constant, an import, or a string (reflection). The list is hard-coded, like INTERNET in the
 * manifest check, so it cannot be weakened by editing a configuration file.
 *
 * `NetworkStatsManager`, `NetworkStats`, and `PACKAGE_USAGE_STATS` are allowed: whole-word matching keeps
 * `UsageStats` from matching inside other names.
 */
val FORBIDDEN_USAGE_APIS: List<String> = listOf(
    "UsageStatsManager",
    "UsageEvents",
    "UsageStats",
    "queryUsageStats",
    "queryEvents",
    "queryEventStats",
    "queryAndAggregateUsageStats",
    "USAGE_STATS_SERVICE",
)

/**
 * Returns one violation per forbidden reference in [source] (Kotlin or Java), as `path:line: …`. Comments are
 * ignored, so documentation may explain the rule; string literals are checked.
 */
fun findForbiddenUsageApis(path: String, source: String): List<String> =
    findForbiddenReferences(path, source, FORBIDDEN_USAGE_APIS, "forbidden usage-events API reference")

/**
 * Shared by the source checks: one violation per whole-word reference to one of [names] in [source], as
 * `path:line: <label>: <name>`, ignoring comments.
 */
fun findForbiddenReferences(path: String, source: String, names: List<String>, label: String): List<String> {
    val patterns = names.map { it to Regex("\\b${Regex.escape(it)}\\b") }
    return withoutComments(source).lines().flatMapIndexed { index, line ->
        patterns.filter { (_, pattern) -> pattern.containsMatchIn(line) }
            .map { (name, _) -> "$path:${index + 1}: $label: $name" }
    }
}

/**
 * [source] with every comment replaced by spaces (line breaks kept, so line numbers stay right). Understands line
 * comments, block comments (nested, as in Kotlin), string and character literals with escapes, and raw strings.
 */
internal fun withoutComments(source: String): String {
    val out = StringBuilder(source.length)
    var i = 0
    var blockDepth = 0
    var inLineComment = false
    var stringDelimiter: String? = null
    while (i < source.length) {
        val c = source[i]
        val next = source.getOrNull(i + 1)
        val step = when {
            inLineComment -> {
                if (c == '\n') inLineComment = false
                out.append(if (c == '\n') '\n' else ' ')
                1
            }
            blockDepth > 0 -> when {
                c == '/' && next == '*' -> { blockDepth++; out.append("  "); 2 }
                c == '*' && next == '/' -> { blockDepth--; out.append("  "); 2 }
                else -> { out.append(if (c == '\n') '\n' else ' '); 1 }
            }
            stringDelimiter == RAW -> if (source.startsWith(RAW, i)) {
                stringDelimiter = null
                out.append(RAW)
                RAW.length
            } else {
                out.append(c)
                1
            }
            stringDelimiter != null -> when {
                c == '\\' && next != null -> { out.append(c).append(next); 2 }
                c.toString() == stringDelimiter -> { stringDelimiter = null; out.append(c); 1 }
                else -> { out.append(c); 1 }
            }
            c == '/' && next == '/' -> { inLineComment = true; out.append("  "); 2 }
            c == '/' && next == '*' -> { blockDepth = 1; out.append("  "); 2 }
            source.startsWith(RAW, i) -> { stringDelimiter = RAW; out.append(RAW); RAW.length }
            c == '"' || c == '\'' -> { stringDelimiter = c.toString(); out.append(c); 1 }
            else -> { out.append(c); 1 }
        }
        i += step
    }
    return out.toString()
}

private const val RAW = "\"\"\""
