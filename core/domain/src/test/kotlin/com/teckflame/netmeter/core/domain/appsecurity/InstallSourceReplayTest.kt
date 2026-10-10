package com.teckflame.netmeter.core.domain.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * TC-V05-007 replay (OD-053, decided 2026-10-09): classifies the 177 user-installed apps of probe P13 with the real
 * classifier. Reads the local, uncommitted probe output (P13 install sources, P11 pre-installed flags) in
 * `Claude outputs/v05-probe/`, or in the folder given with `-Pnetmeter.probeDir=<path>`; **skipped** when it is
 * absent (CI, other machines), never failed. Prints counts and
 * categories only: no package name leaves this test, and no probe data is copied into the repository.
 *
 * "The 33 named cases" (V0.5 Plan §9.1) are the apps installed neither by an app store, nor by the package
 * installer, nor through adb: every app whose installer is visible and on no store or package-installer list, plus
 * every app whose installer is hidden while Android reports the package source "store".
 */
class InstallSourceReplayTest {
    @Test
    fun probeAppsGetTheExpectedCategories() {
        val dir = probeDir()
        val p13 = dir?.resolve("p13InstallSource-result.txt")
        val p11 = dir?.resolve("p11Coverage-result.txt")
        assumeTrue("Local probe output not present: replay skipped", p13?.isFile == true && p11?.isFile == true)

        val preinstalled = rows(requireNotNull(p11)).associate { it[0] to (it[1] == "true") }
        val apps = rows(requireNotNull(p13)).map { (name, fields) -> probeApp(name, fields, preinstalled) }
        val categories = apps.map { app ->
            val isPreinstalled = preinstalled[app.packageName] == true
            InstallSourceClassifier.classify(app.packageName, isPreinstalled, app.installer).category
        }
        val counts = categories.groupingBy { it }.eachCount()
        val named = apps.indices.filter { isNamedCase(apps[it].installer) }
        val namedCounts = named.groupingBy { categories[it] }.eachCount()

        println("P13 replay: ${apps.size} apps; categories ${counts.toSortedMap()}")
        println("P13 replay: ${named.size} named cases; categories ${namedCounts.toSortedMap()}")
        assertEquals(177, apps.size)
        assertEquals(EXPECTED, counts)
        assertEquals(33, named.size)
        assertEquals(0, namedCounts[InstallSourceCategory.SIDELOADED] ?: 0)
    }

    private class ProbeApp(val packageName: String, val installer: InstallerInfo)

    private fun probeApp(packageName: String, fields: String, preinstalled: Map<String, Boolean>): ProbeApp {
        val values = fields.split(" ").associate { it.substringBefore("=") to it.substringAfter("=") }
        val installing = values["installing"]?.takeUnless { it == "null" }
        val info = InstallerInfo(
            installingPackage = installing,
            initiatingPackage = values["initiating"]?.takeUnless { it == "null" },
            packageSource = values["source"]?.toIntOrNull()?.let { PackageSource.entries.getOrNull(it) },
            installerPreinstalled = installing?.let { preinstalled[it] },
        )
        return ProbeApp(packageName, info)
    }

    private fun isNamedCase(installer: InstallerInfo): Boolean {
        val installing = installer.installingPackage
        return if (installing == null) {
            installer.packageSource == PackageSource.STORE
        } else {
            installing !in InstallSourceClassifier.APP_STORES &&
                installing !in InstallSourceClassifier.PACKAGE_INSTALLERS
        }
    }

    /** Tab-separated rows of a probe result file, without comments; the probe wrote UTF-8 or UTF-16 with a BOM. */
    private fun rows(file: File): List<List<String>> {
        val bytes = file.readBytes()
        val utf16 = bytes.size >= 2 && (bytes[0] == BOM_FF && bytes[1] == BOM_FE)
        val text = String(bytes, if (utf16) Charsets.UTF_16 else Charsets.UTF_8).removePrefix("﻿")
        return text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.trim().split("\t") }
    }

    /**
     * The probe folder: the system property [PROBE_DIR_PROPERTY] if set (Gradle passes `-Pnetmeter.probeDir=<path>`
     * on), otherwise `Claude outputs/v05-probe` in the repository root, found from the test's working directory.
     */
    private fun probeDir(): File? = System.getProperty(PROBE_DIR_PROPERTY)?.let(::File)
        ?: generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?.resolve("Claude outputs/v05-probe")

    private companion object {
        const val PROBE_DIR_PROPERTY = "netmeter.probeDir"
        val EXPECTED = mapOf(
            InstallSourceCategory.APP_STORE to 139,
            InstallSourceCategory.RESTORED to 19,
            InstallSourceCategory.PREINSTALLED_OR_OEM to 7,
            InstallSourceCategory.WEB_APP to 4,
            InstallSourceCategory.UNKNOWN to 4,
            InstallSourceCategory.SIDELOADED to 4,
        )
        const val BOM_FF: Byte = -1
        const val BOM_FE: Byte = -2
    }
}
