package com.teckflame.netmeter.testing.screenshot

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.designsystem.theme.NetMeterTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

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
 *   (`cmd uimode night`, `settings put system font_scale`) and put back afterwards, so the system bars and the font
 *   size are as a user would have them. Because the settings are system-wide, CI runs these runs with
 *   `--no-parallel` (no other module's test may run at the same time).
 * - **The theme follows the variant, not only the system (V0.96 step 5):** on the API 29 emulator the night-mode
 *   switch didn't take effect (every dark capture of the V0.96 run was light, the status bar too), so the activity is
 *   given the variant's theme itself: `NetMeterTheme(darkTheme = …)` and `enableEdgeToEdge` with the variant's system
 *   bar styles (as `MainActivity`'s `enableEdgeToEdge()` picks them for the system's mode). Each capture is then
 *   checked: a dark capture must be dark and show the dark scheme's background, a light one the light scheme's
 *   ([assertTheme]), so a wrong theme fails the run instead of passing silently.
 * - **No system dialog in a capture (V0.96 step 5):** before each capture, [assertNoSystemDialog] looks for an
 *   "isn't responding" or a crash dialog in the window list (`dumpsys window windows`, one shell command; the second
 *   re-run showed that walking every window's accessibility tree, with interactive-window retrieval switched on,
 *   loaded the API 33 emulator's system server); only when one is there is accessibility used, to press "Wait" in the
 *   active window. If a dialog is still there 5 s later the test fails. The last ANR's reason
 *   (`dumpsys activity lastanr`) is logged.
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
            switchTo(variant)
            shots.forEachIndexed { index, shot ->
                captureOne(folder, "$module-${shot.name}", variant, shot, firstOfVariant = index == 0)
            }
        }
    }

    /**
     * Sets the variant's night mode and font size (once per variant, as in V0.95), then waits once: until the main
     * thread is idle, and [SWITCH_SETTLE_MS] more for System UI to redraw. V0.96 step 5: this replaced step 3's
     * status-bar polling (a full screenshot every 100 ms for up to 5 s before every capture), which starved System UI on
     * the API 33 and 37 emulators; the second re-run also dropped the accessibility-event idle wait (nothing that turns
     * on more accessibility work).
     */
    private fun switchTo(variant: Variant) {
        shell("cmd uimode night ${variant.night}")
        shell("settings put system font_scale ${variant.fontScale}")
        val reported = shell("cmd uimode night").trim()
        if (!reported.endsWith(variant.night)) {
            // The theme is set by the rule anyway; logged so a system that ignores the switch is visible in logcat.
            Log.w(TAG, "Night mode not applied on API ${Build.VERSION.SDK_INT}: asked ${variant.night}, got $reported")
        }
        instrumentation.waitForIdleSync()
        Thread.sleep(SWITCH_SETTLE_MS)
    }

    private fun captureOne(folder: File, name: String, variant: Variant, shot: Shot, firstOfVariant: Boolean) {
        var background = 0
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { variant.dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { variant.dark },
                )
                activity.setContent {
                    NetMeterTheme(darkTheme = variant.dark) {
                        background = MaterialTheme.colorScheme.background.toArgb()
                        shot.content()
                    }
                }
            }
            var previous: Bitmap? = null
            settle()
            var statusBarHeight = 0
            scenario.onActivity { activity ->
                statusBarHeight = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    ?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
            }
            if (firstOfVariant) awaitStatusBar(variant, statusBarHeight, name)
            for (page in 1..(if (shot.scroll) MAX_PAGES else 1)) {
                if (page > 1) swipeUp(requireNotNull(previous))
                settle()
                assertNoSystemDialog(name)
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                assertNotNull("No screenshot of $name", bitmap)
                if (previous != null && bitmap.sameAs(previous)) break
                val part = if (page == 1) name else "$name-$page"
                assertTheme(bitmap, variant, background, statusBarHeight, dialog = !shot.scroll, name = part)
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
     * V0.96 UX-04, made cheap in step 5: only for the first shot after a switch, at most [STATUS_BAR_CHECKS] checks
     * [STATUS_BAR_CHECK_MS] apart, until the status bar strip (its inset height) contains icon pixels of the colour the
     * variant needs (dark icons on a light theme, light icons on a dark theme). If they never appear it logs a warning
     * and captures anyway, so a real status-bar bug in the app stays visible in the image.
     */
    private fun awaitStatusBar(variant: Variant, statusBarHeight: Int, name: String) {
        if (statusBarHeight <= 0) return
        repeat(STATUS_BAR_CHECKS) { check ->
            val screen = instrumentation.uiAutomation.takeScreenshot() ?: return
            val ready = iconPixels(screen, statusBarHeight, darkIcons = !variant.dark) >= MIN_ICON_PIXELS
            screen.recycle()
            if (ready) return
            if (check < STATUS_BAR_CHECKS - 1) Thread.sleep(STATUS_BAR_CHECK_MS)
        }
        Log.w(TAG, "Status bar not redrawn for ${variant.theme} after $STATUS_BAR_CHECKS checks: $name")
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

    /**
     * V0.96 step 5: the capture shows the variant's theme. Below the status bar and above the navigation bar (the
     * bottom [NAVIGATION_BAR_SHARE]): a dark capture's mean brightness is below [DARK_MAX_BRIGHTNESS] (a dialog's scrim
     * only darkens it further); a light screen's is above [LIGHT_MIN_BRIGHTNESS]; and a screen (not a dialog, whose
     * scrim changes every pixel behind it) shows the scheme's [background] colour on at least
     * [MIN_BACKGROUND_SHARE] of the pixels. The values are in the failure message, for the CI log.
     */
    private fun assertTheme(bitmap: Bitmap, variant: Variant, background: Int, top: Int, dialog: Boolean, name: String) {
        val bottom = (bitmap.height * (1 - NAVIGATION_BAR_SHARE)).toInt()
        val rows = (bottom - top).coerceAtLeast(1)
        val pixels = IntArray(bitmap.width * rows)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, top.coerceAtLeast(0), bitmap.width, rows)
        val sampled = pixels.filterIndexed { index, _ -> index % SAMPLE_STRIDE == 0 }
        val brightness = sampled.sumOf { (Color.red(it) + Color.green(it) + Color.blue(it)) / (3 * 255.0) } /
            sampled.size
        val backgroundShare = sampled.count { it.near(background) }.toDouble() / sampled.size
        val wrong = when {
            variant.dark && brightness >= DARK_MAX_BRIGHTNESS -> "a dark capture is light"
            !variant.dark && !dialog && brightness <= LIGHT_MIN_BRIGHTNESS -> "a light capture is dark"
            !dialog && backgroundShare < MIN_BACKGROUND_SHARE -> "the ${variant.theme} scheme's background is missing"
            else -> return
        }
        val measured = "mean brightness %.2f, background #%06X on %.1f %% of the pixels"
            .format(brightness, background and 0xFFFFFF, backgroundShare * 100)
        fail("$name (${variant.theme}, API ${Build.VERSION.SDK_INT}): $wrong: $measured")
    }

    private fun Int.near(other: Int): Boolean =
        abs(Color.red(this) - Color.red(other)) <= COLOR_TOLERANCE &&
            abs(Color.green(this) - Color.green(other)) <= COLOR_TOLERANCE &&
            abs(Color.blue(this) - Color.blue(other)) <= COLOR_TOLERANCE

    /**
     * V0.96 step 5: no system dialog over the screen. An "isn't responding" dialog gets "Wait" once and
     * [DIALOG_WAIT_MS]; if it, or a crash dialog, is still there, the test fails: a screenshot run never passes with a
     * dialog in its images. The last ANR's reason is logged for the CI log.
     */
    private fun assertNoSystemDialog(name: String) {
        val found = systemDialog() ?: return
        Log.w(TAG, "System dialog before $name: \"$found\"; pressing Wait")
        logLastAnr()
        if (found.startsWith(ANR_TITLE)) pressWait()
        Thread.sleep(DIALOG_WAIT_MS)
        val still = systemDialog() ?: return
        fail("A system dialog is over the screen before capturing $name (API ${Build.VERSION.SDK_INT}): \"$still\"")
    }

    /**
     * The title of a system "isn't responding" or crash dialog window ("Application Not Responding: <process>",
     * "Application Error: <process>"), from the window list, or null. No accessibility.
     */
    private fun systemDialog(): String? = DIALOG_WINDOW.find(shell("dumpsys window windows"))?.groupValues?.get(1)

    /** "Wait" in the active window (the dialog has the focus); accessibility only now, and only in that window. */
    private fun pressWait() {
        instrumentation.uiAutomation.rootInActiveWindow
            ?.findAccessibilityNodeInfosByText(WAIT)
            ?.firstOrNull { it.isClickable && it.text?.toString().equals(WAIT, ignoreCase = true) }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ?: Log.w(TAG, "No \"$WAIT\" button in the active window")
    }

    /** The last ANR's process and reason lines (`dumpsys activity lastanr`), in logcat's main buffer. */
    private fun logLastAnr() {
        shell("dumpsys activity lastanr").lineSequence()
            .map { it.trim() }
            .filter { line -> ANR_LINES.any { line.startsWith(it) } }
            .take(MAX_ANR_LINES)
            .forEach { Log.w(TAG, "Last ANR: $it") }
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
        ;

        val dark: Boolean get() = night == "yes"
    }

    private companion object {
        const val ARGUMENT = "runScreenshots"
        const val TAG = "NetMeterScreenshots"
        const val SETTLE_MS = 700L
        const val SWITCH_SETTLE_MS = 1_500L
        const val PNG_QUALITY = 100
        const val SWIPE_MS = 400
        const val MAX_PAGES = 6
        const val STATUS_BAR_CHECKS = 3
        const val STATUS_BAR_CHECK_MS = 500L

        /** Enough pixels for the clock's digits, so a strip with no visible icon at all doesn't count. */
        const val MIN_ICON_PIXELS = 200
        const val DARK_ICON_LUMINANCE = 0.15f
        const val LIGHT_ICON_LUMINANCE = 0.6f
        val NIGHT_MODES = setOf("yes", "no", "auto")

        /** `enableEdgeToEdge()`'s default navigation bar scrims (androidx.activity's `EdgeToEdge.kt`). */
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

        /**
         * The theme check: the V0.96 run measured a mean brightness of about 0.92 (235) on the light API 29 "dark"
         * captures and about 0.22 (55) on the dark API 33 and 37 ones.
         */
        const val DARK_MAX_BRIGHTNESS = 0.45
        const val LIGHT_MIN_BRIGHTNESS = 0.55
        const val MIN_BACKGROUND_SHARE = 0.05
        const val COLOR_TOLERANCE = 4
        const val NAVIGATION_BAR_SHARE = 0.06
        const val SAMPLE_STRIDE = 7

        const val DIALOG_WAIT_MS = 5_000L
        const val WAIT = "Wait"
        const val ANR_TITLE = "Application Not Responding"
        const val MAX_ANR_LINES = 12

        /** A system dialog's window in `dumpsys window windows`: `Window{1a2b3c u0 Application Not Responding: …}`. */
        val DIALOG_WINDOW = Regex("""Window\{\p{XDigit}+ u\d+ ((?:$ANR_TITLE|Application Error): [^}\s]+)\}""")

        /** The lines of `dumpsys activity lastanr` worth logging: the process, the reason, the subject. */
        val ANR_LINES = listOf("ANR in", "Reason", "Subject", "PID", "Parent", "mLastAnrDump", "Package")
    }
}
