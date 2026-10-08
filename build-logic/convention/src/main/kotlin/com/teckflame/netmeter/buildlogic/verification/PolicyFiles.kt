package com.teckflame.netmeter.buildlogic.verification

/** Non-blank, non-comment lines of a policy file under `config/`. */
fun policyLines(text: String): List<String> =
    text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

/** Permission allowlist with `${applicationId}` replaced. */
fun parsePermissionAllowlist(text: String, applicationId: String): Set<String> =
    policyLines(text).map { it.replace("\${applicationId}", applicationId) }.toSet()

/** Package-visibility allowlist lines: `action | category`, where `-` means no category (SEC-CTRL-016). */
fun parseQueriesAllowlist(text: String): Set<QueryIntent> =
    policyLines(text).map { line ->
        val parts = line.split("|").map { it.trim() }
        require(parts.size == 2 && parts[0].isNotEmpty()) { "Invalid queries-allowlist line: \"$line\"" }
        QueryIntent(action = parts[0], category = parts[1].takeUnless { it == "-" })
    }.toSet()

/** Exported-component allowlist lines: `component | permission` where `-` means no permission. */
fun parseExportedAllowlist(text: String): Map<String, String?> =
    policyLines(text).associate { line ->
        val parts = line.split("|").map { it.trim() }
        require(parts.size == 2 && parts[0].isNotEmpty()) { "Invalid exported-allowlist line: \"$line\"" }
        parts[0] to parts[1].takeUnless { it == "-" }
    }

/** Component allowlist lines (SEC-CTRL-017): `component | where it comes from`; only the name is used. */
fun parseComponentAllowlist(text: String): Set<String> =
    policyLines(text).map { line ->
        val name = line.substringBefore("|").trim()
        require(name.isNotEmpty()) { "Invalid component-allowlist line: \"$line\"" }
        name
    }.toSet()
