package com.teckflame.netmeter.testing.screenshot

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * One screen or dialog to capture: its file-name part (`list`), its content with fixed data, and whether it is
 * scrolled page by page ([scroll]; not for a dialog, whose message would scroll instead of the screen).
 */
class Shot(val name: String, val scroll: Boolean = true, val content: @Composable () -> Unit)

/**
 * V0.95 step 7 (TC-V095-009, plan §10 option A, OD-107): screenshots of every screen and dialog of the eight waivers,
 * for the owner's visual review on API 29 and 33 (and 37). Shared by the feature modules' screenshot classes (added
 * to each one's `androidTest` sources by `netmeter.android.feature`; the screens are internal to their module).
 *
 * - **Runs only with `-e runScreenshots true`** (the weekly and manual CI runs); otherwise the assumption skips it,
 *   which still counts as an executed test for the CI's zero-tests check. Never passed on the owner's phone.
 * - **Like the user's own settings:** dark theme and font size are set system-wide through the shell
 *   (`cmd uimode night`, `settings put system font_scale`) and put back afterwards, so each screenshot shows the app
 *   as it runs: `enableEdgeToEdge()` as `MainActivity`, `NetMeterTheme` as it is (the NetLucid scheme on every
 *   API level, ADR-0022), the system bars. Because the settings are system-wide, CI runs these runs with
 *   `--no-parallel` (no other module's test may run at the same time).
 * - **The whole screen** through `UiAutomation.takeScreenshot()` (framework, no dependency): a dialog is a window of
 *   its own, which Compose's `captureToImage` of the activity's content would leave out.
 * - **Fixed data only:** every screen is given its module's test fixtures; no installed app, network, or user data.
 * - **The whole screen, page by page:** after the first image, a screen is swiped up by about half its height and
 *   captured again (`-2`, `-3`, …) until it no longer moves, at most [MAX_PAGES] images.
 * - Files: `<api>-<screen>-<theme>-<font>.png` (`33-appsecurity-list-dark-200.png`, then
 *   `33-appsecurity-list-2-dark-200.png` for the next page) in AGP's additional test output
 *   (`additionalTestOutputDir`), which `connectedAndroidTest` copies to
 *   `build/outputs/connected_android_test_additional_output/` (**Verify** on the first weekly run).
 */
class ScreenshotRule : TestRule {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val requested = InstrumentationRegistry.getArguments().getString(ARGUMENT)
            assumeTrue("Runs only with -e $ARGUMENT true (weekly and manual CI runs)", requested == "true")
            val fontScale = shell("settings get system font_scale").trim()
            val nightMode = shell("cmd uimode night").trim().substringAfterLast(' ').lowercase()
            // Both settings are put back however the test ends (a failed capture, an exception), each even if the
            // other's restore fails.
            try {
                base.evaluate()
            } finally {
                try {
                    if (fontScale.isEmpty() || fontScale == "null") {
                        shell("settings delete system font_scale")
                    } else {
                        shell("settings put system font_scale $fontScale")
                    }
                } finally {
                    shell("cmd uimode night ${if (nightMode in NIGHT_MODES) nightMode else "no"}")
                }
            }
        }
    }

    /** Captures every one of [shots] in light and dark, at the default and at twice the font size. */
    fun capture(module: String, shots: List<Shot>) {
        val names = shots.map { it.name }
        check(names.size == names.toSet().size) { "Duplicate screenshot names in $module: $names" }
        val folder = outputFolder()
        Variant.entries.forEach { variant ->
            shell("cmd uimode night ${variant.night}")
            shell("settings put system font_scale ${variant.fontScale}")
            Thread.sleep(SETTLE_MS)
            shots.forEach { shot -> captureOne(folder, "$module-${shot.name}", variant, shot) }
        }
    }

    private fun captureOne(folder: File, name: String, variant: Variant, shot: Shot) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge()
                activity.setContent { NetMeterTheme { shot.content() } }
            }
            var previous: Bitmap? = null
            settle()
            var statusBarHeight = 0
            scenario.onActivity { activity ->
                statusBarHeight = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    ?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
            }
            awaitStatusBar(variant, statusBarHeight, name)
            for (page in 1..(if (shot.scroll) MAX_PAGES else 1)) {
                if (page > 1) swipeUp(requireNotNull(previous))
                settle()
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                assertNotNull("No screenshot of $name", bitmap)
                if (previous != null && bitmap.sameAs(previous)) break
                val part = if (page == 1) name else "$name-$page"
                val file = File(folder, "${Build.VERSION.SDK_INT}-$part-${variant.theme}-${variant.font}.png")
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
                Log.i(TAG, "Saved ${file.name}")
                previous?.recycle()
                previous = bitmap
            }
            previous?.recycle()
        }
    }

    /**
     * V0.96 UX-04: after the night mode is switched, System UI can take longer than [SETTLE_MS] to redraw the status
     * bar, so the first capture of a variant showed light icons on the light background (every module's first light
     * 200 % shot on API 33). Android has no call that reports when the status bar has been redrawn for a new night mode
     * on API 29–37, so this waits for the result itself: until the status bar strip (its inset height) contains icon
     * pixels of the colour the variant needs (dark icons on a light theme, light icons on a dark theme), checked every
     * [STATUS_BAR_POLL_MS], at most [STATUS_BAR_TIMEOUT_MS]. On a timeout it logs a warning and captures anyway, so a
     * real status-bar bug in the app stays visible in the image instead of failing the run.
     */
    private fun awaitStatusBar(variant: Variant, statusBarHeight: Int, name: String) {
        if (statusBarHeight <= 0) return
        val darkIcons = variant.night == "no"
        val deadline = SystemClock.uptimeMillis() + STATUS_BAR_TIMEOUT_MS
        while (true) {
            val screen = instrumentation.uiAutomation.takeScreenshot() ?: return
            val ready = iconPixels(screen, statusBarHeight, darkIcons) >= MIN_ICON_PIXELS
            screen.recycle()
            if (ready) return
            if (SystemClock.uptimeMillis() > deadline) {
                Log.w(TAG, "Status bar not redrawn for ${variant.theme} after $STATUS_BAR_TIMEOUT_MS ms: $name")
                return
            }
            Thread.sleep(STATUS_BAR_POLL_MS)
        }
    }

    /** Pixels in the top [height] rows that are dark (for [darkIcons]) or light, by their luminance. */
    private fun iconPixels(screen: Bitmap, height: Int, darkIcons: Boolean): Int {
        val rows = minOf(height, screen.height)
        val pixels = IntArray(screen.width * rows)
        screen.getPixels(pixels, 0, screen.width, 0, 0, screen.width, rows)
        return pixels.count { pixel ->
            val luminance = Color.luminance(pixel)
            if (darkIcons) luminance < DARK_ICON_LUMINANCE else luminance > LIGHT_ICON_LUMINANCE
        }
    }

    /** About half a screen up, in the middle of the screen (a drag, never a tap). */
    private fun swipeUp(screen: Bitmap) {
        val x = screen.width / 2
        shell("input swipe $x ${screen.height * 3 / 4} $x ${screen.height / 4} $SWIPE_MS")
    }

    private fun settle() {
        instrumentation.waitForIdleSync()
        Thread.sleep(SETTLE_MS)
        instrumentation.waitForIdleSync()
    }

    private fun outputFolder(): File {
        val path = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val folder = path?.let(::File) ?: File(instrumentation.targetContext.externalMediaDirs.first(), "screenshots")
        if (path == null) Log.w(TAG, "No additionalTestOutputDir argument; writing to $folder (not copied by AGP)")
        folder.mkdirs()
        return folder
    }

    /** Runs [command] as the shell and returns its output (read to the end, so the command has finished). */
    private fun shell(command: String): String {
        val descriptor: ParcelFileDescriptor = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream: FileInputStream ->
            stream.readBytes().decodeToString()
        }
    }

    private enum class Variant(val theme: String, val night: String, val font: String, val fontScale: String) {
        LIGHT_DEFAULT("light", "no", "100", "1.0"),
        DARK_DEFAULT("dark", "yes", "100", "1.0"),
        LIGHT_LARGE("light", "no", "200", "2.0"),
        DARK_LARGE("dark", "yes", "200", "2.0"),
    }

    private companion object {
        const val ARGUMENT = "runScreenshots"
        const val TAG = "NetMeterScreenshots"
        const val SETTLE_MS = 700L
        const val PNG_QUALITY = 100
        const val SWIPE_MS = 400
        const val MAX_PAGES = 6
        const val STATUS_BAR_POLL_MS = 100L
        const val STATUS_BAR_TIMEOUT_MS = 5_000L

        /** Enough pixels for the clock's digits, so a strip with no visible icon at all doesn't count. */
        const val MIN_ICON_PIXELS = 200
        const val DARK_ICON_LUMINANCE = 0.15f
        const val LIGHT_ICON_LUMINANCE = 0.6f
        val NIGHT_MODES = setOf("yes", "no", "auto")
    }
}
