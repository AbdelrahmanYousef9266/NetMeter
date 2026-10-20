package com.teckflame.netmeter.buildlogic.verification

import java.io.File

/**
 * `verifyNoKeystoresInRepo` (V0.95 step 4; OD-016, ADR-0020, SEC-CTRL-009, TC-V095-011): no signing material may ever
 * be in the repository. The upload key lives offline, outside it (docs/04-security-privacy/release-signing.md).
 */

/** File extensions of keystores, private keys, and certificates with keys. Matched case-insensitively. */
val SIGNING_MATERIAL_EXTENSIONS: Set<String> = setOf("jks", "keystore", "p12", "pfx", "pk8", "pem")

/** Property files whose only purpose is signing values. */
val SIGNING_PROPERTY_FILE_NAMES: Set<String> = setOf("keystore.properties", "signing.properties")

/** Property files the build reads from inside the repository; none may hold an upload-key value. */
val REPOSITORY_PROPERTY_FILE_NAMES: Set<String> = setOf("gradle.properties", "local.properties")

/** The prefix of the four release-signing names (NETMETER_UPLOAD_STORE_FILE and the others). */
const val UPLOAD_SIGNING_PREFIX: String = "NETMETER_UPLOAD_"

/** Directories never scanned: build outputs, Gradle and IDE state, Git's own files, and the local "Claude outputs". */
val KEYSTORE_SCAN_SKIPPED_DIRECTORIES: Set<String> = setOf("build", ".gradle", ".git", ".idea", "Claude outputs")

private const val GUIDANCE = "keys and their values must live outside the repository " +
    "(environment variables or ~/.gradle/gradle.properties; docs/04-security-privacy/release-signing.md)"

/**
 * The violations of one file at [relativePath]: a keystore-like file or a signing property file by its name, or a
 * `NETMETER_UPLOAD_*` key in a repository property file. [content] is read only for those property files. A message
 * names the path and, for a property, the key's name, never a value.
 */
fun findSigningMaterial(relativePath: String, content: () -> String): List<String> {
    val name = relativePath.substringAfterLast('/')
    val extension = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return when {
        extension in SIGNING_MATERIAL_EXTENSIONS -> listOf("$relativePath: a key or keystore file; $GUIDANCE")
        name in SIGNING_PROPERTY_FILE_NAMES -> listOf("$relativePath: a signing property file; $GUIDANCE")
        name in REPOSITORY_PROPERTY_FILE_NAMES -> uploadSigningKeys(content()).map { key ->
            "$relativePath: $key is set in a file in the repository; $GUIDANCE"
        }
        else -> emptyList()
    }
}

/** The names of the `NETMETER_UPLOAD_*` keys set in a Java properties [text] (comments and blank lines ignored). */
internal fun uploadSigningKeys(text: String): List<String> = text.lineSequence()
    .map { it.trimStart() }
    .filter { it.isNotEmpty() && !it.startsWith('#') && !it.startsWith('!') }
    .map { line -> line.takeWhile { it != '=' && it != ':' && !it.isWhitespace() } }
    .filter { it.startsWith(UPLOAD_SIGNING_PREFIX) }
    .distinct()
    .toList()

/** Every violation under [root], walking the whole tree except [KEYSTORE_SCAN_SKIPPED_DIRECTORIES], sorted by path. */
fun findSigningMaterialIn(root: File): List<String> = root.walkTopDown()
    .onEnter { it == root || it.name !in KEYSTORE_SCAN_SKIPPED_DIRECTORIES }
    .filter { it.isFile }
    .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
    .flatMap { file -> findSigningMaterial(file.relativeTo(root).invariantSeparatorsPath) { file.readText() } }
    .toList()
