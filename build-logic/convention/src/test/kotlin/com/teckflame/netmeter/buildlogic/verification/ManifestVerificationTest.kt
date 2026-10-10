package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fixture tests for the merged-manifest check (TC-V01-010, -011, -012; PRIV-CTRL-011).
 * Fixtures are copies of the real merged release manifest with one change each.
 * The policy is built from the real files in `config/manifest/`.
 */
class ManifestVerificationTest {
    private val configDir = File("../../config/manifest")

    private fun policy(extraAllowedPermissions: Set<String> = emptySet()) = ManifestPolicy(
        permissionAllowlist = parsePermissionAllowlist(
            File(configDir, "permission-allowlist.txt").readText(),
            applicationId = "com.teckflame.netmeter",
        ) + extraAllowedPermissions,
        forbiddenPermissions = policyLines(File(configDir, "forbidden-permissions.txt").readText()).toSet(),
        exportedAllowlist = parseExportedAllowlist(File(configDir, "exported-allowlist.txt").readText()),
        requireNonDebuggable = true,
        allowedQueryIntents = parseQueriesAllowlist(File(configDir, "queries-allowlist.txt").readText()),
    )

    private fun violations(fixture: String, policy: ManifestPolicy = policy()): List<String> {
        val stream = requireNotNull(javaClass.getResourceAsStream("/manifests/$fixture")) { "Missing fixture $fixture" }
        val result = stream.use { verifyManifest(it, policy) }
        println("[$fixture] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun cleanReleaseManifestPasses() {
        assertEquals(emptyList<String>(), violations("clean.xml"))
    }

    /** V0.2 (ADR-0012): the two allowlisted network permissions pass. */
    @Test
    fun v02NetworkPermissionsPass() {
        assertEquals(emptyList<String>(), violations("network-permissions.xml"))
    }

    /** V0.2 (ADR-0012, OD-019): location and NEARBY_WIFI_DEVICES stay forbidden. */
    @Test
    fun locationAndNearbyWifiPermissionsFail() {
        assertEquals(
            listOf(
                "Forbidden permission requested: android.permission.ACCESS_FINE_LOCATION",
                "Forbidden permission requested: android.permission.ACCESS_COARSE_LOCATION",
                "Forbidden permission requested: android.permission.NEARBY_WIFI_DEVICES",
            ),
            violations("location-and-nearby-wifi.xml"),
        )
    }

    /** V0.3 (ADR-0013): Usage Access and the launcher-apps <queries> intent pass. */
    @Test
    fun v03UsageAccessAndLauncherQueriesPass() {
        assertEquals(emptyList<String>(), violations("usage-access-and-launcher-queries.xml"))
    }

    /** V0.3: PACKAGE_USAGE_STATS passes only because of its allowlist entry (ADR-0013). */
    @Test
    fun usageAccessFailsWithoutItsAllowlistEntry() {
        val base = policy()
        val withoutEntry = base.copy(permissionAllowlist = base.permissionAllowlist - USAGE_ACCESS)
        assertEquals(
            listOf("Permission not on the allowlist: $USAGE_ACCESS"),
            violations("usage-access-and-launcher-queries.xml", withoutEntry),
        )
    }

    /** V0.3 (ADR-0013, OD-023): QUERY_ALL_PACKAGES stays forbidden. */
    @Test
    fun queryAllPackagesFails() {
        assertEquals(
            listOf("Forbidden permission requested: android.permission.QUERY_ALL_PACKAGES"),
            violations("query-all-packages.xml"),
        )
    }

    /** SEC-CTRL-016: only the launcher intent is allowed in <queries>; packages, providers, other intents fail. */
    @Test
    fun queriesOtherThanTheLauncherIntentFail() {
        assertEquals(
            listOf(
                "<queries> intent not on the allowlist: actions=[android.intent.action.VIEW], " +
                    "categories=[android.intent.category.BROWSABLE], data=true",
                "<queries> package query not allowed: com.example.bank",
                "<queries> provider query not allowed: com.example.contacts.provider",
            ),
            violations("queries-not-allowed.xml"),
        )
    }

    /** V0.5 (ADR-0015, OD-041 b, TC-V05-015): the launcher intent and the four targeted intents pass. */
    @Test
    fun v05TargetedQueriesPass() {
        assertEquals(emptyList<String>(), violations("v05-targeted-queries.xml"))
    }

    /** SEC-CTRL-016 (TC-V05-015): one query beyond the approved V0.5 set fails, even an intent with a single action. */
    @Test
    fun queryBeyondTheV05SetFails() {
        assertEquals(
            listOf("<queries> intent not on the allowlist: actions=[android.view.InputMethod], categories=[], data=false"),
            violations("v05-extra-query.xml"),
        )
    }

    /** SEC-CTRL-016: the launcher intent fails too if it is removed from the allowlist. */
    @Test
    fun launcherQueryFailsWithoutItsAllowlistEntry() {
        val result = violations("usage-access-and-launcher-queries.xml", policy().copy(allowedQueryIntents = emptySet()))
        assertEquals(1, result.size)
        assertTrue(result.single().startsWith("<queries> intent not on the allowlist: actions=[android.intent.action.MAIN]"))
    }

    @Test
    fun internetPermissionFails() {
        assertEquals(listOf("Forbidden permission requested: android.permission.INTERNET"), violations("internet.xml"))
    }

    @Test
    fun internetFailsEvenWhenAddedToTheAllowlist() {
        val permissive = policy(extraAllowedPermissions = setOf("android.permission.INTERNET"))
        assertEquals(
            listOf("Forbidden permission requested: android.permission.INTERNET"),
            violations("internet.xml", permissive),
        )
    }

    @Test
    fun internetFailsEvenWhenRemovedFromTheForbiddenFile() {
        val weakened = policy(extraAllowedPermissions = setOf("android.permission.INTERNET"))
            .copy(forbiddenPermissions = emptySet())
        assertEquals(
            listOf("Forbidden permission requested: android.permission.INTERNET"),
            violations("internet.xml", weakened),
        )
    }

    @Test
    fun unlistedExportedComponentFails() {
        assertEquals(
            listOf("Exported service not on the allowlist: com.example.tracker.UploadService"),
            violations("unlisted-export.xml"),
        )
    }

    @Test
    fun backupEnabledFails() {
        assertEquals(listOf("android:allowBackup must be \"false\" but is \"true\""), violations("backup-enabled.xml"))
    }

    @Test
    fun emojiCompatInitializerFails() {
        assertEquals(
            listOf("Forbidden startup initializer present: androidx.emoji2.text.EmojiCompatInitializer"),
            violations("emoji-initializer.xml"),
        )
    }

    @Test
    fun cleartextAndDebuggableFail() {
        assertEquals(
            listOf(
                "android:usesCleartextTraffic must be \"false\" but is \"true\"",
                "Release manifest must not be debuggable",
            ),
            violations("cleartext-and-debuggable.xml"),
        )
    }

    @Test
    fun allowlistedReceiverWithoutItsPermissionFails() {
        val result = violations("receiver-without-permission.xml")
        assertEquals(1, result.size)
        assertTrue(result.single().startsWith("Exported receiver androidx.profileinstaller.ProfileInstallReceiver must be protected by android.permission.DUMP"))
    }

    @Test
    fun nonSignatureCustomPermissionFails() {
        val result = violations("normal-custom-permission.xml")
        assertEquals(1, result.size)
        assertTrue(result.single().contains("must have protectionLevel=\"signature\""))
    }

    private companion object {
        const val USAGE_ACCESS = "android.permission.PACKAGE_USAGE_STATS"
    }
}
