package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests for `verifyNoKeystoresInRepo` (V0.95 step 4; OD-016, TC-V095-011): keystore and key files by extension,
 * signing property files by name, `NETMETER_UPLOAD_*` keys in a repository property file (named, never their value),
 * and the skipped directories.
 */
class KeystoreVerificationTest {
    @get:Rule
    val tree = TemporaryFolder()

    @Test
    fun everyKeyAndKeystoreExtensionFails() {
        listOf("app/upload.jks", "a.keystore", "x/b.P12", "c.pfx", "d.pk8", "e.pem").forEach { path ->
            val result = findSigningMaterial(path) { error("not read") }
            assertEquals(path, 1, result.size)
            assertTrue(result.single(), result.single().startsWith("$path: a key or keystore file"))
        }
    }

    @Test
    fun signingPropertyFilesFailByName() {
        listOf("keystore.properties", "app/signing.properties").forEach { path ->
            assertEquals(1, findSigningMaterial(path) { error("not read") }.size)
        }
    }

    @Test
    fun anUploadKeyInARepositoryPropertyFileFailsWithItsNameOnly() {
        val text = "# NETMETER_UPLOAD_KEY_ALIAS=commented\norg.gradle.jvmargs=-Xmx2g\n" +
            "NETMETER_UPLOAD_KEY_PASSWORD=secret-value\n  NETMETER_UPLOAD_STORE_FILE : /x\nNETMETER_UPLOAD_KEY_ALIAS secret2\n"

        val result = findSigningMaterial("local.properties") { text }

        assertEquals(3, result.size)
        assertTrue(result[0].startsWith("local.properties: NETMETER_UPLOAD_KEY_PASSWORD is set in a file in the repository"))
        assertTrue(result[1].contains("NETMETER_UPLOAD_STORE_FILE"))
        assertTrue(result[2].contains("NETMETER_UPLOAD_KEY_ALIAS"))
        assertTrue("never a value", result.none { "secret" in it || "/x" in it })
        assertEquals(1, findSigningMaterial("core/data/gradle.properties") { "NETMETER_UPLOAD_KEY_ALIAS=a" }.size)
    }

    @Test
    fun otherFilesAndPropertiesPass() {
        assertEquals(emptyList<String>(), findSigningMaterial("gradle.properties") { "org.gradle.caching=true\n" })
        assertEquals(emptyList<String>(), findSigningMaterial("app/build.gradle.kts") { error("not read") })
        assertEquals(emptyList<String>(), findSigningMaterial("docs/release-signing.md") { error("not read") })
        assertEquals(emptyList<String>(), findSigningMaterial("other.properties") { "NETMETER_UPLOAD_KEY_ALIAS=a" })
        assertEquals(emptyList<String>(), findSigningMaterial("pemfile.txt") { error("not read") })
    }

    @Test
    fun theTreeWalkSkipsBuildOutputsAndToolState() {
        listOf("build", "app/build", ".gradle", ".git", ".idea", "Claude outputs").forEach {
            tree.newFolder(*it.split('/').toTypedArray()).resolve("inside.jks").writeText("")
        }
        assertTrue(findSigningMaterialIn(tree.root).isEmpty())

        tree.newFolder("app", "src").resolve("leaked.keystore").writeText("")
        tree.root.resolve("gradle.properties").writeText("NETMETER_UPLOAD_STORE_PASSWORD=x\n")

        val result = findSigningMaterialIn(tree.root)
        assertEquals(2, result.size)
        assertTrue(result[0].startsWith("app/src/leaked.keystore: "))
        assertTrue(result[1].startsWith("gradle.properties: NETMETER_UPLOAD_STORE_PASSWORD "))
        assertFalse(result.any { "=x" in it })
    }
}
