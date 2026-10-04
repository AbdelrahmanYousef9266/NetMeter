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
}
