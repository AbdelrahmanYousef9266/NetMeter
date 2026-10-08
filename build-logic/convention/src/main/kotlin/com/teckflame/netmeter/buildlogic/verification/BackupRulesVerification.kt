package com.teckflame.netmeter.buildlogic.verification

import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * PRIV-CTRL-003 / NFR-PRIVACY-004 (TC-V04-017): the backup rules must keep every NetMeter file out of cloud backup
 * and device-to-device transfer. These domains hold NetMeter's data: `database` (the Room history database and its
 * helper files), `file` (the DataStore settings file in `files/datastore/`), `sharedpref`, and `root` (the whole
 * data directory). Each must be excluded with path ".", and no `<include>` may exist anywhere.
 */
val REQUIRED_BACKUP_EXCLUSIONS: Set<String> = setOf("root", "file", "database", "sharedpref")

private fun parseRules(xml: String): Element {
    val factory = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    return factory.newDocumentBuilder().parse(xml.byteInputStream()).documentElement
}

private fun Element.childElements(): List<Element> =
    (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

/** Violations of one rule section (`cloud-backup`, `device-transfer`, or `full-backup-content`). */
private fun sectionViolations(file: String, section: Element): List<String> {
    val violations = mutableListOf<String>()
    val children = section.childElements()
    children.filter { it.tagName == "include" }.forEach {
        violations += "$file: <${section.tagName}> must not contain <include domain=\"${it.getAttribute("domain")}\">"
    }
    val excluded = children
        .filter { it.tagName == "exclude" && it.getAttribute("path") == "." }
        .map { it.getAttribute("domain") }
        .toSet()
    (REQUIRED_BACKUP_EXCLUSIONS - excluded).sorted().forEach {
        violations += "$file: <${section.tagName}> must contain <exclude domain=\"$it\" path=\".\" />"
    }
    return violations
}

/** Android 12+ rules (`android:dataExtractionRules`): both cloud backup and device transfer, each excluding all. */
fun verifyDataExtractionRules(file: String, xml: String): List<String> {
    val root = parseRules(xml)
    if (root.tagName != "data-extraction-rules") return listOf("$file: root element must be <data-extraction-rules>")
    val sections = root.childElements()
    return listOf("cloud-backup", "device-transfer").flatMap { name ->
        val matching = sections.filter { it.tagName == name }
        if (matching.isEmpty()) listOf("$file: <$name> is missing") else matching.flatMap { sectionViolations(file, it) }
    }
}

/** Android 10–11 rules (`android:fullBackupContent`): excluding all. */
fun verifyFullBackupContent(file: String, xml: String): List<String> {
    val root = parseRules(xml)
    if (root.tagName != "full-backup-content") return listOf("$file: root element must be <full-backup-content>")
    return sectionViolations(file, root)
}
