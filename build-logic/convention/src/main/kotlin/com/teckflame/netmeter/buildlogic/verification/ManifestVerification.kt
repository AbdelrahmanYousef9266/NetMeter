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
 * What a merged manifest is allowed to contain (Security Architecture, "V0.1 manifest allowlists").
 *
 * @property exportedAllowlist component name → required `android:permission`, or null for none.
 * @property requireNonDebuggable true for release variants.
 */
data class ManifestPolicy(
    val permissionAllowlist: Set<String>,
    val forbiddenPermissions: Set<String>,
    val exportedAllowlist: Map<String, String?>,
    val requireNonDebuggable: Boolean,
)

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private val COMPONENT_TAGS = listOf("activity", "activity-alias", "service", "receiver", "provider")

/** Returns every policy violation in [manifest]. An empty list means the manifest is compliant. */
fun verifyManifest(manifest: InputStream, policy: ManifestPolicy): List<String> {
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

    // PRIV-CTRL-011: forbidden startup initializers.
    application.children("provider").flatMap { it.children("meta-data") }
        .mapNotNull { it.androidAttr("name") }
        .filter { it in FORBIDDEN_STARTUP_INITIALIZERS }
        .forEach { violations += "Forbidden startup initializer present: $it" }

    return violations
}

private fun Element.children(tag: String): List<Element> {
    val nodes = childNodes
    return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == tag }
}

private fun Element.androidAttr(name: String): String? = if (hasAttributeNS(ANDROID_NS, name)) getAttributeNS(ANDROID_NS, name) else null
