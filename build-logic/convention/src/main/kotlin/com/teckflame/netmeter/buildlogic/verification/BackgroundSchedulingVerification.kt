package com.teckflame.netmeter.buildlogic.verification

import org.w3c.dom.Element
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

/*
 * OD-097, NFR-BATTERY-001 (V0.9 Plan §8, ADR-0019): NetMeter does no background work. `verifyNoBackgroundScheduling`
 * fails when production code (every module's `src/main`) could schedule or run work outside a visible screen. Like
 * the usage-events check, the names are hard-coded, comments are ignored, and **string literals are checked**, so
 * reflection by name (for example `Class.forName("androidx.work.WorkManager")`) fails too.
 *
 * What other gates already cover (OD-097 option A, step 4):
 * - Permissions: `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`,
 *   `USE_EXACT_ALARM` are on `config/manifest/forbidden-permissions.txt`, checked by `verify<Variant>MergedManifest`.
 * - Library components (for example AndroidX ProfileInstaller's receiver, allowlisted since V0.1, OD-009): the
 *   component allowlist (SEC-CTRL-017) of `verify<Variant>MergedManifest`.
 * - The WorkManager dependency: `androidx.work:*` on `config/dependencies/denylist.txt` (SEC-CTRL-005).
 * This gate adds the source rules below and **NetMeter's own** `<service>` and `<receiver>` declarations.
 */

/** Whole-word names (and package prefixes) that production code must not reference, as code or as a string. */
val FORBIDDEN_BACKGROUND_SCHEDULING_APIS: List<String> = listOf(
    "androidx.work",
    "WorkManager",
    "android.app.job",
    "JobScheduler",
    "JobService",
    "JobInfo",
    "AlarmManager",
    "ALARM_SERVICE",
    "AlarmManagerCompat",
    "startForegroundService",
    "startForeground",
    "LifecycleService",
    "AbstractThreadedSyncAdapter",
    "SyncAdapter",
)

/**
 * Classes that must not be extended in production code (a service or a receiver runs without a visible screen), with
 * their package-qualified forms. Kotlin (`: Service(`) and Java (`extends Service`) are both matched.
 */
val FORBIDDEN_BACKGROUND_SUPERCLASSES: List<String> = listOf("Service", "BroadcastReceiver", "LifecycleService")

private val SUPERCLASS_PATTERNS: List<Pair<String, Regex>> = FORBIDDEN_BACKGROUND_SUPERCLASSES.map { name ->
    val qualified = """(?:[A-Za-z_][\w]*\.)*${Regex.escape(name)}"""
    name to Regex(""":\s*$qualified\s*\(|\bextends\s+$qualified\b""")
}

private const val API_LABEL = "forbidden background scheduling API (OD-097)"
private const val SUBCLASS_LABEL = "forbidden background component subclass (OD-097)"

/**
 * One violation per forbidden reference in [source] (Kotlin or Java), as `path:line: <label>: <name>`. Comments are
 * ignored; string literals are checked.
 */
fun findBackgroundScheduling(path: String, source: String): List<String> {
    val apis = findForbiddenReferences(path, source, FORBIDDEN_BACKGROUND_SCHEDULING_APIS, API_LABEL)
    val subclasses = withoutComments(source).lines().flatMapIndexed { index, line ->
        SUPERCLASS_PATTERNS.filter { (_, pattern) -> pattern.containsMatchIn(line) }
            .map { (name, _) -> "$path:${index + 1}: $SUBCLASS_LABEL: $name" }
    }
    return apis + subclasses
}

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private const val TOOLS_NAMESPACE = "http://schemas.android.com/tools"

/**
 * One violation per `<service>` or `<receiver>` that NetMeter's own code declares in a module manifest
 * ([ownPackage] or a relative `.Name`). A declaration with `tools:node="remove"` (removing a library component, as
 * `:core:database` does for Room's invalidation service) is not a declaration. Library components re-declared under
 * their own names are left to the component allowlist of `verify<Variant>MergedManifest`.
 */
fun findOwnBackgroundComponents(path: String, manifest: InputStream, ownPackage: String): List<String> {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val root = factory.newDocumentBuilder().parse(manifest).documentElement
    val applications = root.childElements("application")
    return applications.flatMap { application ->
        listOf("service", "receiver").flatMap { tag -> application.childElements(tag) }
    }.filter { component ->
        val name = component.getAttributeNS(ANDROID_NAMESPACE, "name")
        val removed = component.getAttributeNS(TOOLS_NAMESPACE, "node") == "remove"
        !removed && (name.startsWith(".") || name == ownPackage || name.startsWith("$ownPackage."))
    }.map { component ->
        "$path: NetMeter's own <${component.tagName}> is not allowed (OD-097, no background work): " +
            component.getAttributeNS(ANDROID_NAMESPACE, "name")
    }
}

private fun Element.childElements(tag: String): List<Element> {
    val nodes = childNodes
    return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }.filter { it.tagName == tag }
}
