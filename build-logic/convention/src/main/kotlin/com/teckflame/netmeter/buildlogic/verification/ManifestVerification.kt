package com.teckflame.netmeter.buildlogic.verification

import org.w3c.dom.Element
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Permissions that fail the check even if someone adds them to the allowlist or removes them from the
 * forbidden-permissions file. INTERNET stays here until an ADR introduces it (planned V0.6, ADR-0006).
 */
val ALWAYS_FORBIDDEN_PERMISSIONS: Set<String> = setOf("android.permission.INTERNET")

/** Library startup initializers that must not be present (PRIV-CTRL-011). */
val FORBIDDEN_STARTUP_INITIALIZERS: Set<String> = setOf("androidx.emoji2.text.EmojiCompatInitializer")

/**
 * Components that must never be in the merged manifest, with the reason (SEC-CTRL-018, OD-036). Hard-coded, like
 * INTERNET, so a configuration edit cannot allow them. NetMeter is single-process and never enables Room's
 * multi-instance invalidation; Room 3 (and Room 2) declare this service in their library manifests.
 */
val FORBIDDEN_COMPONENTS: Map<String, String> = mapOf(
    "androidx.room3.MultiInstanceInvalidationService" to
        "Room multi-instance invalidation is not used (single process); remove it with tools:node=\"remove\" " +
        "in :core:database's manifest",
    "androidx.room.MultiInstanceInvalidationService" to
        "Room multi-instance invalidation is not used (single process); remove it with tools:node=\"remove\"",
)

/** One allowed `<queries>` `<intent>`: exactly one action, at most one category, no data (SEC-CTRL-016). */
data class QueryIntent(val action: String, val category: String?)

/**
 * What a merged manifest is allowed to contain (Security Architecture, "V0.1 manifest allowlists").
 *
 * @property exportedAllowlist component name → required `android:permission`, or null for none.
 * @property requireNonDebuggable true for release variants.
 * @property allowedQueryIntents the only `<queries>` intents allowed; `<package>` and `<provider>` never are.
 * @property componentAllowlist SEC-CTRL-017: every activity, activity-alias, service, receiver, and provider,
 *   exported or not, must be in this set. Null skips the check (fixture tests of the other rules).
 */
data class ManifestPolicy(
    val permissionAllowlist: Set<String>,
    val forbiddenPermissions: Set<String>,
    val exportedAllowlist: Map<String, String?>,
    val requireNonDebuggable: Boolean,
    val allowedQueryIntents: Set<QueryIntent> = emptySet(),
    val componentAllowlist: Set<String>? = null,
)

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private val COMPONENT_TAGS = listOf("activity", "activity-alias", "service", "receiver", "provider")

/**
 * Returns every policy violation in [manifest]. An empty list means the manifest is compliant.
 *
 * @param componentOrigins component name → where it came from (from the manifest-merger blame report, see
 *   [parseManifestBlameOrigins]), used only to make component violations actionable.
 */
fun verifyManifest(
    manifest: InputStream,
    policy: ManifestPolicy,
    componentOrigins: Map<String, String> = emptyMap(),
): List<String> {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val root = factory.newDocumentBuilder().parse(manifest).documentElement
    val violations = mutableListOf<String>()

    // SEC-CTRL-001: permissions.
    val requested = (root.children("uses-permission") + root.children("uses-permission-sdk-23"))
        .map { it.androidAttr("name").orEmpty() }
    requested.forEach { permission ->
        when {
            permission in ALWAYS_FORBIDDEN_PERMISSIONS || permission in policy.forbiddenPermissions ->
                violations += "Forbidden permission requested: $permission"
            permission !in policy.permissionAllowlist ->
                violations += "Permission not on the allowlist: $permission"
        }
    }
    root.children("permission").forEach { declared ->
        val name = declared.androidAttr("name")
        val protection = declared.androidAttr("protectionLevel")
        if (protection != "signature") {
            violations += "Declared permission $name must have protectionLevel=\"signature\" but has \"$protection\""
        }
    }

    // SEC-CTRL-016: package visibility (ADR-0013).
    violations += queriesViolations(root, policy.allowedQueryIntents)

    // PRIV-CTRL-003, SEC-CTRL-003, SEC-CTRL-004: application attributes.
    val application = root.children("application").singleOrNull()
    if (application == null) {
        violations += "Manifest has no single <application> element"
        return violations
    }
    if (application.androidAttr("allowBackup") != "false") {
        violations += "android:allowBackup must be \"false\" but is \"${application.androidAttr("allowBackup")}\""
    }
    if (application.androidAttr("dataExtractionRules").isNullOrBlank()) {
        violations += "android:dataExtractionRules is missing"
    }
    if (application.androidAttr("fullBackupContent").isNullOrBlank()) {
        violations += "android:fullBackupContent is missing"
    }
    if (application.androidAttr("usesCleartextTraffic") != "false") {
        violations += "android:usesCleartextTraffic must be \"false\" but is \"${application.androidAttr("usesCleartextTraffic")}\""
    }
    if (application.androidAttr("networkSecurityConfig").isNullOrBlank()) {
        violations += "android:networkSecurityConfig is missing"
    }
    if (policy.requireNonDebuggable && application.androidAttr("debuggable") == "true") {
        violations += "Release manifest must not be debuggable"
    }

    // SEC-CTRL-002: exported components.
    COMPONENT_TAGS.flatMap { application.children(it) }.forEach { component ->
        val name = component.androidAttr("name").orEmpty()
        val exported = component.androidAttr("exported")
        val permission = component.androidAttr("permission")
        when {
            exported == null && component.children("intent-filter").isNotEmpty() ->
                violations += "${component.tagName} $name has an intent-filter but no explicit android:exported"
            exported == "true" && name !in policy.exportedAllowlist ->
                violations += "Exported ${component.tagName} not on the allowlist: $name"
            exported == "true" && policy.exportedAllowlist[name] != permission ->
                violations += "Exported ${component.tagName} $name must be protected by " +
                    "${policy.exportedAllowlist[name] ?: "no permission"} but has ${permission ?: "none"}"
        }
    }

    // SEC-CTRL-018 and SEC-CTRL-017: banned components, then every component (exported or not) allowlisted.
    COMPONENT_TAGS.flatMap { application.children(it) }.forEach { component ->
        val name = component.androidAttr("name").orEmpty()
        val description = "${component.tagName} $name (exported=${component.androidAttr("exported") ?: "unset"}), " +
            "added by ${componentOrigins[name] ?: "an unknown manifest (no merger blame report)"}"
        when {
            name in FORBIDDEN_COMPONENTS ->
                violations += "Forbidden component present (SEC-CTRL-018): $description. ${FORBIDDEN_COMPONENTS[name]}."
            policy.componentAllowlist != null && name !in policy.componentAllowlist ->
                violations += "Component not on the allowlist (SEC-CTRL-017): $description. Review it; then add it " +
                    "to config/manifest/component-allowlist.txt with its source and reason, or remove it with " +
                    "tools:node=\"remove\"."
        }
    }

    // PRIV-CTRL-011: forbidden startup initializers.
    application.children("provider").flatMap { it.children("meta-data") }
        .mapNotNull { it.androidAttr("name") }
        .filter { it in FORBIDDEN_STARTUP_INITIALIZERS }
        .forEach { violations += "Forbidden startup initializer present: $it" }

    return violations
}

/** Every `<queries>` entry must be an allowlisted intent; `<package>`, `<provider>`, and anything else fail. */
private fun queriesViolations(root: Element, allowed: Set<QueryIntent>): List<String> =
    root.children("queries").flatMap { it.elementChildren() }.mapNotNull { query ->
        when (query.tagName) {
            "intent" -> {
                val actions = query.children("action").map { it.androidAttr("name").orEmpty() }
                val categories = query.children("category").map { it.androidAttr("name").orEmpty() }
                val hasData = query.children("data").isNotEmpty()
                val intent = QueryIntent(actions.singleOrNull().orEmpty(), categories.singleOrNull())
                if (actions.size == 1 && categories.size <= 1 && !hasData && intent in allowed) {
                    null
                } else {
                    "<queries> intent not on the allowlist: actions=$actions, categories=$categories, data=$hasData"
                }
            }
            "package" -> "<queries> package query not allowed: ${query.androidAttr("name")}"
            "provider" -> "<queries> provider query not allowed: ${query.androidAttr("authorities")}"
            else -> "Unexpected element in <queries>: ${query.tagName}"
        }
    }

private fun Element.elementChildren(): List<Element> {
    val nodes = childNodes
    return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>()
}

private fun Element.children(tag: String): List<Element> {
    val nodes = childNodes
    return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == tag }
}

private fun Element.androidAttr(name: String): String? = if (hasAttributeNS(ANDROID_NS, name)) getAttributeNS(ANDROID_NS, name) else null

private val BLAME_NAME = Regex("""^\d+\s+android:name="([^"]+)"""")
private val BLAME_SOURCE = Regex("""^\d+-->(.*)$""")
private val LINE_SUFFIX = Regex(""":\d+:\d+(-\d+(:\d+)?)?$""")

/**
 * Component name → origin, from AGP's manifest-merger blame report (`manifest-merger-blame-<variant>-report.txt`):
 * each `android:name="…"` line is followed by a `-->` line naming its source. The origin is the library coordinate
 * (`[group:module:version]`), a manifest path relative to [rootPath], or "the manifest merger" for injected lines.
 * The first occurrence of each name wins. Unknown formats give no entry, never an error.
 */
fun parseManifestBlameOrigins(report: String, rootPath: String? = null): Map<String, String> {
    val lines = report.lines()
    val origins = linkedMapOf<String, String>()
    lines.forEachIndexed { index, line ->
        val name = BLAME_NAME.find(line)?.groupValues?.get(1) ?: return@forEachIndexed
        val source = lines.getOrNull(index + 1)?.let { BLAME_SOURCE.find(it)?.groupValues?.get(1) } ?: return@forEachIndexed
        origins.putIfAbsent(name, simplifyOrigin(source.trim(), rootPath))
    }
    return origins
}

private fun simplifyOrigin(source: String, rootPath: String?): String = when {
    source.startsWith("[") -> source.substringBefore("]") + "]"
    source == "INJECTED" -> "the manifest merger"
    else -> {
        val path = source.replace(LINE_SUFFIX, "").replace('\\', '/')
        val root = rootPath?.replace('\\', '/')?.trimEnd('/')
        if (root != null && path.startsWith("$root/", ignoreCase = true)) path.substring(root.length + 1) else path
    }
}
