package com.teckflame.netmeter.core.testing.golden

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A module's `res/values/strings.xml` read the way aapt2 compiles it, for JVM golden tests that must render text
 * without Android (V0.7 step 10a, TC-V07-022). Rendering is `Resources.getString`: a string without arguments is
 * returned as compiled; with arguments it is `String.format` of the compiled template.
 *
 * aapt2's string processing, as implemented here: XML entities resolved; an unescaped `"` starts or ends a quoted
 * run (the quote is removed, whitespace inside is kept); outside quotes every run of whitespace becomes one space and
 * leading and trailing whitespace is dropped; escapes `\'` `\"` `\\` `\n` `\t` `\@` `\?` `\uXXXX`. A string with a
 * child element (`xliff:g`, styling) is **refused**, so text this reader cannot render faithfully fails a test instead
 * of passing wrongly. Each feature's instrumented `StringTemplatesTest` compares every template read here with
 * Android's own compiled resources on CI (API 29, 33, 36).
 */
class AndroidStringResources(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>) {
    /** The text of string [name], as `getString(id)` (no [args]) or `getString(id, *args)` gives it. */
    fun render(name: String, args: List<String> = emptyList()): String {
        val template = strings[name] ?: error("No string resource '$name'")
        return if (args.isEmpty()) template else String.format(Locale.US, template, *args.toTypedArray())
    }

    /**
     * The text of plurals [name] for [count], as `getQuantityString(id, count, count)` gives it in English: "one"
     * for 1, "other" otherwise (V0.7 step 12b).
     */
    fun renderPlural(name: String, count: Int): String {
        val items = plurals[name] ?: error("No plurals resource '$name'")
        val template = items[if (count == 1) "one" else "other"] ?: error("No quantity for $count in '$name'")
        return String.format(Locale.US, template, count)
    }

    /**
     * Every template, one line each (`name=text`, plurals `name#quantity=text`), sorted; a line break in a text is
     * written as `\n`. The instrumented test reads this list and compares it with Android's resources.
     */
    fun templateLines(): List<String> {
        val plain = strings.map { (name, text) -> "$name=${text.oneLine()}" }
        val quantities = plurals.flatMap { (name, items) ->
            items.map { (quantity, text) -> "$name#$quantity=${text.oneLine()}" }
        }
        return (plain + quantities).sorted()
    }

    companion object {
        fun parse(file: File): AndroidStringResources {
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val root = document.documentElement
            val strings = sortedMapOf<String, String>()
            val plurals = sortedMapOf<String, Map<String, String>>()
            root.children("string").forEach { strings[it.getAttribute("name")] = compile(it) }
            root.children("plurals").forEach { element ->
                plurals[element.getAttribute("name")] =
                    element.children("item").associate { it.getAttribute("quantity") to compile(it) }.toSortedMap()
            }
            return AndroidStringResources(strings, plurals)
        }

        /** aapt2's processing of one string's text (see the class documentation). */
        @Suppress("CyclomaticComplexMethod", "NestedBlockDepth") // One pass over the characters, as aapt2 does.
        fun process(raw: String): String {
            val out = StringBuilder()
            var quoted = false
            var pendingSpace = false
            var i = 0
            fun append(text: String) {
                if (pendingSpace && out.isNotEmpty()) out.append(' ')
                pendingSpace = false
                out.append(text)
            }
            while (i < raw.length) {
                val c = raw[i]
                when {
                    c == '\\' && i + 1 < raw.length -> {
                        val next = raw[i + 1]
                        i++
                        when (next) {
                            'n' -> append("\n")

                            't' -> append("\t")

                            'u' -> {
                                append(raw.substring(i + 1, i + UNICODE_DIGITS + 1).toInt(HEX).toChar().toString())
                                i += UNICODE_DIGITS
                            }

                            else -> append(next.toString())
                        }
                    }

                    c == '"' -> quoted = !quoted

                    !quoted && c.isWhitespace() -> pendingSpace = true

                    else -> append(c.toString())
                }
                i++
            }
            return out.toString()
        }

        private fun compile(element: Element): String {
            val nested = element.childNodes.let { nodes -> (0 until nodes.length).map(nodes::item) }
                .any { it.nodeType == Node.ELEMENT_NODE }
            require(!nested) { "'${element.getAttribute("name")}' has markup; this reader refuses it" }
            return process(element.textContent)
        }

        private fun Element.children(tag: String): List<Element> = childNodes.let { nodes ->
            (0 until nodes.length).map(nodes::item).filterIsInstance<Element>().filter { it.tagName == tag }
        }

        private fun String.oneLine(): String = replace("\\", "\\\\").replace("\n", "\\n")

        private const val UNICODE_DIGITS = 4
        private const val HEX = 16
    }
}

/** A generated `R.string` class as resource id → resource name (the ids the code refers to). */
fun resourceNames(stringClass: Class<*>): Map<Int, String> = stringClass.fields.associate { it.getInt(null) to it.name }

/** The repository root: the first directory above the working directory with `settings.gradle.kts`. */
fun repositoryRoot(): File = generateSequence(File("").absoluteFile) { it.parentFile }
    .first { File(it, "settings.gradle.kts").isFile }

/**
 * Golden-record mode (V0.7 step 10a): with [property] set to `true` (a `-P` switch passed to the test JVM) [lines]
 * are written to [record] and the test returns; never in CI. Otherwise [lines] must equal the committed [record]
 * byte for byte (LF); the failure names the first differing line.
 */
fun recordOrCompare(record: File, lines: List<String>, property: String) {
    if (System.getProperty(property) == "true") {
        check(System.getenv("CI").isNullOrBlank()) { "Golden records are never recorded in CI" }
        record.parentFile.mkdirs()
        record.writeText(lines.joinToString("\n", postfix = "\n"))
        return
    }
    check(record.isFile) { "Missing ${record.path}: record it once with -P$property=true" }
    val recorded = record.readText().replace("\r\n", "\n").trimEnd('\n').split('\n')
    val first = (0 until maxOf(recorded.size, lines.size)).firstOrNull { recorded.getOrNull(it) != lines.getOrNull(it) }
    if (first != null) {
        error(
            "${record.name} differs at line ${first + 1} (recorded ${recorded.size} lines, now ${lines.size}):\n" +
                "  recorded: ${recorded.getOrNull(first) ?: "<none>"}\n" +
                "  now:      ${lines.getOrNull(first) ?: "<none>"}",
        )
    }
}
