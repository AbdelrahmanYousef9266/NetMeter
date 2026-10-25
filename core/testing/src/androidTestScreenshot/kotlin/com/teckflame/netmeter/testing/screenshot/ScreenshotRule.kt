package com.teckflame.netmeter.testing.screenshot

import android.app.ActivityManager
import android.app.ActivityManager.ProcessErrorStateInfo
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
 * One screen or dialog to capture: its file-name part (`list`), its content with fixed data, whether it is scrolled
 * page by page ([scroll]; not for a dialog, whose message would scroll instead of the screen), and whether it is a
 * dialog ([dialog]; its scrim changes every pixel behind it, so the theme check skips the background colour).
 */
class Shot(
    val name: String,
    val scroll: Boolean = true,
    val dialog: Boolean = !scroll,
    val content: @Composable () -> Unit,
)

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
 *   ([themeProblem]), so a wrong theme fails the run instead of passing silently.
 * - **Our process never ANRs or crashes (V0.96 step 5):** before each capture, [assertOwnProcessesHealthy] fails the
 *   test if one of our processes (the test APK's, where the screens run, or NetLucid's) is in an error state
 *   (`ActivityManager.getProcessesInErrorState`) or has an "isn't responding" / crash dialog window
 *   (`dumpsys window windows`, one shell command; no accessibility tree: the second re-run showed that walking every
 *   window's tree loaded the API 33 emulator's system server). After each test, the crash and system logs since its
 *   start must have no "FATAL EXCEPTION" and no "ANR in" for our processes ([assertNoOwnCrashOrAnr]).
 * - **Another process's dialog** (System UI's ANR on the API 33 emulator, present before the first capture while Play
 *   services download modules: the third re-run) is logged as a warning with the API level and `lastanr`, "Wait" is
 *   pressed, and the test goes on. The CI screenshot runs hide system error dialogs on the emulator
 *   (`hide_error_dialogs`, `ci.yml`); nothing is hidden anywhere else. A capture still dimmed by a dialog fails the
 *   theme check.
 * - **A System UI restart is retried, nothing else (V0.96 step 5, fourth re-run):** with dialogs hidden, the system
 *   kills and restarts an unresponsive System UI, and a capture can land on the black screen in between. A capture
 *   that fails the theme check is taken again only if System UI restarted during it (its pid changed, or it isn't
 *   running) or the capture is near-black; at most [MAX_RETRIES] times, each logged; then the test fails as before,
 *   listing the retries. A theme failure with System UI unchanged, or a problem of our own processes, fails at once.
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
            val started = System.currentTimeMillis()
            // Both settings are put back however the test ends (a failed capture, an exception), each even if the
            // other's restore fails.
            try {
                base.evaluate()
                assertNoOwnCrashOrAnr(started, description.methodName)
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
     * V0.96 step 7: the Play store screenshots, on API [STORE_API] only (the newest emulator of the screenshot runs),
     * light at 100 %, one capture per shot (the first screen, not scrolled), saved as `<name>.png` (`store-01-…`).
     * The same checks as [capture]: the theme, our processes, the status bar, a System UI restart retried. The shots
     * use invented data only ([StoreFixtures]).
     */
    fun captureStore(shots: List<Shot>) {
        assumeTrue("Store screenshots run on API $STORE_API only", Build.VERSION.SDK_INT == STORE_API)
        val names = shots.map { it.name }
        check(names.size == names.toSet().size) { "Duplicate store screenshot names: $names" }
        val folder = outputFolder()
        val variant = Variant.LIGHT_DEFAULT
        switchTo(variant)
        shots.forEachIndexed { index, shot ->
            captureOne(folder, shot.name, variant, shot, firstOfVariant = index == 0, pages = 1) { "$it.png" }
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

    @Suppress("LongParameterList") // The store capture differs only in its page count and file name.
    private fun captureOne(
        folder: File,
        name: String,
        variant: Variant,
        shot: Shot,
        firstOfVariant: Boolean,
        pages: Int = if (shot.scroll) MAX_PAGES else 1,
        fileName: (part: String) -> String = { "${Build.VERSION.SDK_INT}-$it-${variant.theme}-${variant.font}.png" },
    ) {
        var background = 0
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.applySystemBars(variant)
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
            pages@ for (page in 1..pages) {
                if (page > 1) swipeUp(requireNotNull(previous))
                settle()
                val part = if (page == 1) name else "$name-$page"
                val retries = mutableListOf<String>()
                while (true) {
                    assertOwnProcessesHealthy(name)
                    val pidBefore = systemUiPid()
                    val bitmap = instrumentation.uiAutomation.takeScreenshot()
                    assertNotNull("No screenshot of $name", bitmap)
                    if (previous != null && bitmap.sameAs(previous)) {
                        bitmap.recycle()
                        break@pages
                    }
                    val problem = themeProblem(bitmap, variant, background, statusBarHeight, dialog = shot.dialog)
                    if (problem == null) {
                        val file = File(folder, fileName(part))
                        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
                        Log.i(TAG, "Saved ${file.name}")
                        previous?.recycle()
                        previous = bitmap
                        break
                    }
                    bitmap.recycle()
                    val pidAfter = systemUiPid()
                    val restart = systemUiRestart(pidBefore, pidAfter, problem.brightness)
                    val failure = "$part (${variant.theme}, API ${Build.VERSION.SDK_INT}): ${problem.message}"
                    if (restart == null || retries.size == MAX_RETRIES) {
                        fail(if (retries.isEmpty()) failure else "$failure; after ${retries.joinToString("; ")}")
                    }
                    retries += "retry ${retries.size + 1} (System UI pid $pidBefore -> $pidAfter, $restart)"
                    Log.w(TAG, "$failure: ${retries.last()}")
                    awaitSystemUi()
                    scenario.onActivity { activity -> activity.applySystemBars(variant) }
                    settle()
                    awaitStatusBar(variant, statusBarHeight, part)
                }
            }
            previous?.recycle()
        }
    }

    /** The variant's system bar styles, as `MainActivity`'s `enableEdgeToEdge()` picks them for the system's mode. */
    private fun ComponentActivity.applySystemBars(variant: Variant) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { variant.dark },
            navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { variant.dark },
        )
    }

    /** System UI's pid (`pidof com.android.systemui`), or null if it isn't running. */
    private fun systemUiPid(): Int? = shell("pidof $SYSTEM_UI").trim().split(' ').firstOrNull()?.toIntOrNull()

    /**
     * Why a failed capture counts as a System UI restart (the only reason to take it again), or null: System UI isn't
     * running, its pid changed during the capture, or the capture is near-black (the screen between a kill and the
     * restart, also when the pid changed just before the capture).
     */
    private fun systemUiRestart(pidBefore: Int?, pidAfter: Int?, brightness: Double): String? = when {
        pidAfter == null -> "System UI isn't running"
        pidBefore != pidAfter -> "System UI restarted"
        brightness < NEAR_BLACK_BRIGHTNESS -> "the capture is near-black (%.2f)".format(brightness)
        else -> null
    }

    /**
     * Until System UI runs with the same pid on [SYSTEM_UI_STABLE_CHECKS] checks [SYSTEM_UI_CHECK_MS] apart (at most
     * [SYSTEM_UI_TIMEOUT_MS]), then the main thread's idle wait and the switch's settle time.
     */
    private fun awaitSystemUi() {
        val deadline = System.currentTimeMillis() + SYSTEM_UI_TIMEOUT_MS
        var last: Int? = null
        var stable = 0
        while (stable < SYSTEM_UI_STABLE_CHECKS && System.currentTimeMillis() < deadline) {
            Thread.sleep(SYSTEM_UI_CHECK_MS)
            val pid = systemUiPid()
            stable = if (pid != null && pid == last) stable + 1 else 0
            last = pid
        }
        if (stable < SYSTEM_UI_STABLE_CHECKS) {
            Log.w(TAG, "System UI not stable after $SYSTEM_UI_TIMEOUT_MS ms (pid $last)")
        }
        instrumentation.waitForIdleSync()
        Thread.sleep(SWITCH_SETTLE_MS)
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

    /** A capture that doesn't show its variant's theme: what is wrong, with the values, and its mean brightness. */
    private class ThemeProblem(val message: String, val brightness: Double)

    /**
     * V0.96 step 5: the capture shows the variant's theme, or the problem. Below the status bar and above the
     * navigation bar (the bottom [NAVIGATION_BAR_SHARE]): a dark capture's mean brightness is below
     * [DARK_MAX_BRIGHTNESS] (a dialog's scrim only darkens it further); a light screen's is above
     * [LIGHT_MIN_BRIGHTNESS]; and a screen (not a dialog, whose scrim changes every pixel behind it) shows the scheme's
     * [background] colour on at least [MIN_BACKGROUND_SHARE] of the pixels. The values are in the message, for the CI
     * log.
     */
    private fun themeProblem(
        bitmap: Bitmap,
        variant: Variant,
        background: Int,
        top: Int,
        dialog: Boolean,
    ): ThemeProblem? {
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
            else -> return null
        }
        val measured = "mean brightness %.2f, background #%06X on %.1f %% of the pixels"
            .format(brightness, background and 0xFFFFFF, backgroundShare * 100)
        return ThemeProblem("$wrong: $measured", brightness)
    }

    private fun Int.near(other: Int): Boolean =
        abs(Color.red(this) - Color.red(other)) <= COLOR_TOLERANCE &&
            abs(Color.green(this) - Color.green(other)) <= COLOR_TOLERANCE &&
            abs(Color.blue(this) - Color.blue(other)) <= COLOR_TOLERANCE

    /**
     * V0.96 step 5: our processes are healthy before each capture. One of them in an error state, or with an "isn't
     * responding" or crash dialog, fails the test. Another process's dialog (System UI's on the API 33 emulator) is
     * logged once per test as a warning with the API level and the last ANR, and gets "Wait"; the theme check still
     * fails a capture it dims.
     */
    private fun assertOwnProcessesHealthy(name: String) {
        val api = "API ${Build.VERSION.SDK_INT}"
        val activityManager = instrumentation.targetContext.getSystemService(ActivityManager::class.java)
        activityManager.processesInErrorState.orEmpty().firstOrNull { isOwn(it.processName) }?.let { error ->
            val condition = when (error.condition) {
                ProcessErrorStateInfo.NOT_RESPONDING -> "isn't responding"
                else -> "crashed"
            }
            fail("${error.processName} $condition before capturing $name ($api): ${error.shortMsg}")
        }
        val dialogs = systemDialogs()
        dialogs.firstOrNull { (_, process) -> isOwn(process) }?.let { (title, _) ->
            fail("A dialog of our process is over the screen before capturing $name ($api): \"$title\"")
        }
        val other = dialogs.firstOrNull() ?: return
        if (warned.add(other.first)) {
            Log.w(TAG, "$api: another process's dialog before $name: \"${other.first}\" (not ours)")
            logLastAnr()
        }
        if (other.first.startsWith(ANR_TITLE)) {
            pressWait()
            Thread.sleep(SETTLE_MS)
        }
    }

    /** The titles of a system "isn't responding" or crash dialog window and their processes, from the window list. */
    private fun systemDialogs(): List<Pair<String, String>> = DIALOG_WINDOW.findAll(shell("dumpsys window windows"))
        .map { it.groupValues[1] to it.groupValues[2] }
        .toList()

    /** Dialog titles already logged in this test. */
    private val warned = mutableSetOf<String>()

    /** Our processes: the test APK's (the screens run in it) and NetLucid's (any variant, any process of it). */
    private fun isOwn(process: String): Boolean = ownPackages().any { own ->
        process == own || process.startsWith("$own:") || process.startsWith("$own.")
    }

    private fun ownPackages(): Set<String> =
        setOf(instrumentation.targetContext.packageName, instrumentation.context.packageName, APP_PACKAGE)

    /**
     * V0.96 step 5: after a test, the crash and system logs since [started] have no "FATAL EXCEPTION" in one of our
     * processes (the crash buffer names it on the next line, "Process: …") and no "ANR in" one of them.
     */
    private fun assertNoOwnCrashOrAnr(started: Long, test: String) {
        val since = "%d.%03d".format(started / MILLIS_PER_SECOND, started % MILLIS_PER_SECOND)
        val lines = shell("logcat -d -b crash,system -v brief -T $since").lines()
        Log.i(TAG, "$test: ${lines.size} crash and system log lines since $since checked for our processes")
        val problems = lines.mapIndexedNotNull { index, line ->
            when {
                FATAL in line -> lines.drop(index + 1).take(2)
                    .firstNotNullOfOrNull { PROCESS_LINE.find(it)?.groupValues?.get(1) }
                    ?.takeIf(::isOwn)?.let { "FATAL EXCEPTION in $it" }

                else -> ANR_IN.find(line)?.groupValues?.get(1)?.takeIf(::isOwn)?.let { "ANR in $it" }
            }
        }
        if (problems.isNotEmpty()) {
            fail("$test (API ${Build.VERSION.SDK_INT}): ${problems.distinct().joinToString()}")
        }
    }

    /** "Wait" in the active window (the dialog has the focus); accessibility only now, and only in that window. */
    private fun pressWait() {
        instrumentation.uiAutomation.rootInActiveWindow
            ?.findAccessibilityNodeInfosByText(WAIT)
            ?.firstOrNull { it.isClickable && it.text?.toString().equals(WAIT, ignoreCase = true) }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ?: Log.w(TAG, "No \"$WAIT\" button in the active window")
    }

    /**
     * The first lines of `dumpsys activity lastanr`, as they are, in logcat's main buffer. The third re-run logged
     * nothing: the lines were filtered by expected prefixes ("ANR in", "Reason", …) that this output doesn't use (it
     * prints "<no ANR has occurred since boot>" or the window manager's own fields), so they are no longer filtered.
     */
    private fun logLastAnr() {
        shell("dumpsys activity lastanr").lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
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

        /** The API level of the store screenshots. */
        const val STORE_API = 37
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

        /** A System UI restart: the retries per capture, the near-black brightness, the wait for a stable pid. */
        const val MAX_RETRIES = 2
        const val NEAR_BLACK_BRIGHTNESS = 0.02
        const val SYSTEM_UI = "com.android.systemui"
        const val SYSTEM_UI_STABLE_CHECKS = 2
        const val SYSTEM_UI_CHECK_MS = 1_000L
        const val SYSTEM_UI_TIMEOUT_MS = 30_000L

        const val WAIT = "Wait"
        const val ANR_TITLE = "Application Not Responding"
        const val MAX_ANR_LINES = 20
        const val MILLIS_PER_SECOND = 1_000L

        /** NetLucid's application ID (the app itself; its variants add a suffix). */
        const val APP_PACKAGE = "com.teckflame.netlucid"

        /** A system dialog's window in `dumpsys window windows`: `Window{1a2b3c u0 Application Not Responding: x}`. */
        val DIALOG_WINDOW = Regex("""Window\{\p{XDigit}+ u\d+ ((?:$ANR_TITLE|Application Error): ([^}\s]+))\}""")

        /** The crash buffer's "FATAL EXCEPTION: <thread>", then "Process: <name>, PID: …"; the "ANR in" line. */
        const val FATAL = "FATAL EXCEPTION"
        val PROCESS_LINE = Regex("""Process: ([^,\s]+)""")
        val ANR_IN = Regex("""ANR in ([^\s(]+)""")
    }
}
