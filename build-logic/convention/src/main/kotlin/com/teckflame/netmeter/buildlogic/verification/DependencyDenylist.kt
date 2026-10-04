package com.teckflame.netmeter.buildlogic.verification

/**
 * Returns the [coordinates] (`group:module:version`) that match any `group:module` [patterns]
 * (`*` matches any characters). SEC-CTRL-005.
 */
fun findDeniedDependencies(coordinates: Collection<String>, patterns: Collection<String>): List<String> {
    val regexes = patterns.map { pattern ->
        require(pattern.count { it == ':' } == 1) { "Denylist pattern must be group:module: \"$pattern\"" }
        Regex(pattern.split("*").joinToString(".*") { Regex.escape(it) })
    }
    return coordinates.filter { coordinate ->
        val groupAndModule = coordinate.split(":").take(2).joinToString(":")
        regexes.any { it.matches(groupAndModule) }
    }.sorted()
}
