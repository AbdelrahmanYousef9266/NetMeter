package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fixture tests for the component allowlist (SEC-CTRL-017, TC-V04-021) and the banned Room invalidation service
 * (SEC-CTRL-018, TC-V04-022). `release-0.3.0.xml` is the real merged release manifest of 0.3.0 and `debug-0.4.0.xml`
 * the real merged debug manifest; the `hidden-*.xml` and `room-invalidation-service.xml` fixtures are the 0.3.0
 * release manifest with one non-exported component added. Policies are built from the real files in
 * `config/manifest/`.
 */
class ComponentAllowlistTest {
    private val configDir = File("../../config/manifest")

    private fun config(name: String) = File(configDir, name).readText()

    private fun policy(debug: Boolean) = ManifestPolicy(
        permissionAllowlist = parsePermissionAllowlist(config("permission-allowlist.txt"), "com.teckflame.netmeter"),
        forbiddenPermissions = policyLines(config("forbidden-permissions.txt")).toSet(),
        exportedAllowlist = parseExportedAllowlist(config("exported-allowlist.txt")) +
            if (debug) parseExportedAllowlist(config("exported-allowlist-debug.txt")) else emptyMap(),
        requireNonDebuggable = !debug,
        allowedQueryIntents = parseQueriesAllowlist(config("queries-allowlist.txt")),
        componentAllowlist = parseComponentAllowlist(config("component-allowlist.txt")) +
            if (debug) parseComponentAllowlist(config("component-allowlist-debug.txt")) else emptySet(),
    )

    private fun violations(
        fixture: String,
        debug: Boolean = false,
        origins: Map<String, String> = emptyMap(),
    ): List<String> {
        val stream = requireNotNull(javaClass.getResourceAsStream("/manifests/$fixture")) { "Missing fixture $fixture" }
        val result = stream.use { verifyManifest(it, policy(debug), origins) }
        println("[$fixture] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun releaseManifestOf030Passes() {
        assertEquals(emptyList<String>(), violations("release-0.3.0.xml"))
    }

    @Test
    fun currentDebugManifestPassesWithTheDebugAllowlist() {
        assertEquals(emptyList<String>(), violations("debug-0.4.0.xml", debug = true))
    }

    /** The debug-only tooling activities never pass the release check, so nothing debug-only can ship. */
    @Test
    fun debugOnlyComponentsFailTheReleaseAllowlist() {
        val result = violations("debug-0.4.0.xml", debug = false).filter { "SEC-CTRL-017" in it }
        assertEquals(2, result.size)
        assertTrue(result.any { "activity androidx.compose.ui.tooling.PreviewActivity" in it })
        assertTrue(result.any { "activity androidx.activity.ComponentActivity" in it })
    }

    @Test
    fun releaseAllowlistIsExactlyThe030Components() {
        assertEquals(
            setOf(
                "com.teckflame.netmeter.MainActivity",
                "androidx.startup.InitializationProvider",
                "androidx.profileinstaller.ProfileInstallReceiver",
            ),
            parseComponentAllowlist(config("component-allowlist.txt")),
        )
    }

    @Test
    fun newNonExportedServiceFails() {
        assertEquals(
            listOf(
                "Component not on the allowlist (SEC-CTRL-017): service com.example.sdk.SyncService (exported=false), " +
                    "added by [com.example:sdk:1.0]. Review it; then add it to config/manifest/component-allowlist.txt " +
                    "with its source and reason, or remove it with tools:node=\"remove\".",
            ),
            violations("hidden-service.xml", origins = mapOf("com.example.sdk.SyncService" to "[com.example:sdk:1.0]")),
        )
    }

    @Test
    fun newNonExportedReceiverFails() {
        assertSingleComponentViolation(violations("hidden-receiver.xml"), "receiver com.example.sdk.BootReceiver")
    }

    @Test
    fun newNonExportedProviderFails() {
        assertSingleComponentViolation(violations("hidden-provider.xml"), "provider com.example.sdk.ContextProvider")
    }

    @Test
    fun newNonExportedActivityFails() {
        assertSingleComponentViolation(violations("hidden-activity.xml"), "activity com.example.sdk.ConsentActivity")
    }

    /** Without a blame report the message still names the component and says the source is unknown. */
    @Test
    fun violationWithoutOriginSaysSo() {
        assertTrue(violations("hidden-service.xml").single().contains("added by an unknown manifest (no merger blame report)"))
    }

    @Test
    fun roomInvalidationServiceFailsEvenIfAllowlisted() {
        val allowlisted = policy(debug = false).let {
            it.copy(componentAllowlist = it.componentAllowlist!! + "androidx.room3.MultiInstanceInvalidationService")
        }
        val stream = requireNotNull(javaClass.getResourceAsStream("/manifests/room-invalidation-service.xml"))
        val result = stream.use {
            verifyManifest(it, allowlisted, mapOf(ROOM_SERVICE to "[androidx.room3:room3-runtime-android:3.0.3]"))
        }
        assertEquals(
            listOf(
                "Forbidden component present (SEC-CTRL-018): service $ROOM_SERVICE (exported=false), added by " +
                    "[androidx.room3:room3-runtime-android:3.0.3]. Room multi-instance invalidation is not used " +
                    "(single process); remove it with tools:node=\"remove\" in :core:database's manifest.",
            ),
            result,
        )
    }

    @Test
    fun roomInvalidationServiceFailsWithTheRealAllowlist() {
        val result = violations("room-invalidation-service.xml")
        assertEquals(1, result.size)
        assertTrue(result.single().startsWith("Forbidden component present (SEC-CTRL-018): service $ROOM_SERVICE"))
    }

    @Test
    fun blameReportNamesLibrariesAndLocalManifests() {
        val report = """
            64        <activity
            64-->D:\Projects\NetMeter\app\src\main\AndroidManifest.xml:29:9-36:20
            65            android:name="com.teckflame.netmeter.MainActivity"
            65-->D:\Projects\NetMeter\app\src\main\AndroidManifest.xml:30:13-41
            107        <receiver
            108            android:name="androidx.profileinstaller.ProfileInstallReceiver"
            108-->[androidx.profileinstaller:profileinstaller:1.4.0] C:\Users\x\.gradle\caches\transformed\profileinstaller-1.4.0\AndroidManifest.xml:35:13-76
            120            android:name="com.example.Injected"
            120-->INJECTED
        """.trimIndent()
        assertEquals(
            mapOf(
                "com.teckflame.netmeter.MainActivity" to "app/src/main/AndroidManifest.xml",
                "androidx.profileinstaller.ProfileInstallReceiver" to "[androidx.profileinstaller:profileinstaller:1.4.0]",
                "com.example.Injected" to "the manifest merger",
            ),
            parseManifestBlameOrigins(report, rootPath = "D:\\Projects\\NetMeter"),
        )
    }

    private fun assertSingleComponentViolation(result: List<String>, component: String) {
        assertEquals("One violation expected, got $result", 1, result.size)
        assertTrue(result.single(), result.single().startsWith("Component not on the allowlist (SEC-CTRL-017): $component (exported=false)"))
    }

    private companion object {
        const val ROOM_SERVICE = "androidx.room3.MultiInstanceInvalidationService"
    }
}
