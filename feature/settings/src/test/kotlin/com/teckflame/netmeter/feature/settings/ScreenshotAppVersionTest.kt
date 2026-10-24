package com.teckflame.netmeter.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * V0.96 step 5: the version in the screenshots of Settings and About & Privacy (`ScreenshotAppVersion`, in the shared
 * screenshot sources) is the app's own: `versionName` and `versionCode` of `app/build.gradle.kts`. Read as text, as
 * DataFormatTest reads `strings.xml`.
 */
class ScreenshotAppVersionTest {
    @Test
    fun theScreenshotVersionIsTheAppVersion() {
        val build = File(ROOT, "app/build.gradle.kts").readText()
        val fixture = File(ROOT, FIXTURE).readText()
        assertEquals(
            "versionName",
            find(build, """versionName = "([^"]+)""""),
            find(fixture, """const val NAME: String = "([^"]+)""""),
        )
        assertEquals(
            "versionCode",
            find(build, """versionCode = (\d+)"""),
            find(fixture, """const val CODE: Long = (\d+)"""),
        )
    }

    private fun find(text: String, pattern: String): String =
        requireNotNull(Regex(pattern).find(text)) { "No match for $pattern" }.groupValues[1]

    private companion object {
        /** The unit tests run in the module's directory. */
        val ROOT = File("../..")
        const val FIXTURE =
            "core/testing/src/androidTestScreenshot/kotlin/com/teckflame/netmeter/testing/screenshot/" +
                "ScreenshotAppVersion.kt"
    }
}
