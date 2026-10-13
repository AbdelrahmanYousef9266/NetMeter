package com.teckflame.netmeter.core.data.appsecurity

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.usecase.ScanAppsUseCase
import com.teckflame.netmeter.core.testing.repository.FakeBackgroundHistorySource
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * V0.5 build step 8 phone check (TC-V05-008, -018; OD-041, OD-042, OD-053): the real scan on the reference phone,
 * compared inside the test process with ground truth read through the instrumentation's shell (`pm`, `settings`,
 * `dumpsys`, `cmd appops`). **Writes counts and categories only** (no package name, no app name) to
 * `files/app-scan-check.txt` in the test APK's private storage, pulled with `run-as`, and logs the same counts under
 * [TAG]. Runs only with `runAppScanPhoneCheck=true`; CI never runs it.
 *
 * Step 10 follow-up 0d: the package names of the **user-installed** apps whose overlay state is "default with
 * permission" go to a second private file, [OVERLAY_FILE], for a check by hand in Android's Settings. That file is
 * **local only**: never logged, pulled with `run-as` into `Claude outputs\` (never the repository).
 */
@RunWith(AndroidJUnit4::class)
class AppScanPhoneCheckTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val lines = mutableListOf<String>()

    @Before
    fun requested() {
        assumeTrue(
            "Run with -e runAppScanPhoneCheck true",
            InstrumentationRegistry.getArguments().getString("runAppScanPhoneCheck") == "true",
        )
    }

    @Test
    fun scanMatchesGroundTruth() = runBlocking {
        val repository = DefaultInstalledAppsRepository(
            AndroidPackageInventorySource(context),
            AndroidSpecialAccessSource(context),
            Dispatchers.IO,
        )
        val start = SystemClock.elapsedRealtimeNanos()
        val scanApps = ScanAppsUseCase(
            repository,
            InMemoryFindingMarks(),
            AndroidClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )
        val scan = (scanApps() as DomainResult.Success).value
        val millis = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MILLI

        coverage(scan, millis)
        categories(scan)
        capabilities(scan)
        installers(scan)
        findings(scan)

        File(context.filesDir, "app-scan-check.txt").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    private fun report(line: String) {
        lines += line
        Log.i(TAG, line)
    }

    private fun shell(command: String): List<String> {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readLines() }
    }

    private fun packages(command: String): Set<String> =
        shell(command).map { it.trim() }.filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").substringBefore(" ").trim() }
            .toSet()

    private fun coverage(scan: AppScan, millis: Long) {
        val scanned = scan.apps.map { it.app.packageName }.toSet()
        val userInstalled = packages("pm list packages -3 --user 0")
        val visibleUser = scan.apps.filter { !it.app.preinstalled }
        report("SCAN time_ms=$millis apps=${scan.apps.size} core_left_out=${scan.coreComponentsLeftOut}")
        report(
            "COVERAGE user_installed=${userInstalled.size} visible_user_installed=${visibleUser.size} " +
                "missed=${(userInstalled - scanned).size}",
        )
    }

    private fun categories(scan: AppScan) {
        val user = scan.apps.filter { !it.app.preinstalled }.groupingBy { it.installSource.category }.eachCount()
        val all = scan.apps.groupingBy { it.installSource.category }.eachCount()
        report("CATEGORIES user_installed ${user.toSortedMap()}")
        report("CATEGORIES all_scanned ${all.toSortedMap()}")
    }

    private fun capabilities(scan: AppScan) {
        val apps = scan.apps
        val names = apps.map { it.app.packageName }.toSet()
        compare(SpecialAccess.ACCESSIBILITY, apps, componentPackages(SETTING_ACCESSIBILITY) intersect names)
        compare(SpecialAccess.NOTIFICATION_ACCESS, apps, componentPackages(SETTING_LISTENERS) intersect names)
        compare(SpecialAccess.DEVICE_ADMIN, apps, deviceAdmins() intersect names)
        compare(SpecialAccess.UNRESTRICTED_BATTERY, apps, batteryWhitelist() intersect names)
        appOp(SpecialAccess.USAGE_ACCESS, apps, "GET_USAGE_STATS", "android.permission.PACKAGE_USAGE_STATS")
        appOp(SpecialAccess.OVERLAY, apps, "SYSTEM_ALERT_WINDOW", "android.permission.SYSTEM_ALERT_WINDOW")
        appOp(SpecialAccess.INSTALL_UNKNOWN_APPS, apps, "REQUEST_INSTALL_PACKAGES", null)
        val vpn = apps.count { it.app.isOn(SpecialAccess.VPN_SERVICE) }
        report("CAPABILITY VPN_SERVICE scan_on=$vpn (no shell ground truth)")
        SpecialAccess.entries.forEach { access ->
            report("NOT_AVAILABLE $access ${apps.count { it.app.access(access) == AccessState.NOT_AVAILABLE }}")
        }
    }

    private fun compare(access: SpecialAccess, apps: List<ScannedApp>, truth: Set<String>) {
        val on = apps.filter { it.app.isOn(access) }.map { it.app.packageName }.toSet()
        report(
            "CAPABILITY $access scan_on=${on.size} truth=${truth.size} match=${(on intersect truth).size} " +
                "only_scan=${(on - truth).size} only_truth=${(truth - on).size}",
        )
    }

    /**
     * App-op ground truth: packages whose stored mode is "allow". A stored "default" with the permission granted
     * (Android's own rule) is the separate state DEFAULT_WITH_PERMISSION since step 10, counted as allowed since
     * OD-054 (2026-10-10); those are counted separately, not as mismatches, and must all hold [permission].
     */
    private fun appOp(access: SpecialAccess, apps: List<ScannedApp>, op: String, permission: String?) {
        val output = shell("cmd appops query-op --user 0 $op allow").map { it.trim() }.filter { it.isNotEmpty() }
        val names = apps.map { it.app.packageName }.toSet()
        val truth = output.map { it.substringBefore(" ") }.toSet() intersect names
        // Compared with "allow" only; DEFAULT_WITH_PERMISSION (allowed too, OD-054) is counted on its own.
        val on = apps.filter { it.app.access(access) == AccessState.ON }
        val byPermission = apps.filter { it.app.access(access) == AccessState.DEFAULT_WITH_PERMISSION }
        val explained = byPermission.count { it.app.packageName !in truth && permission in it.app.grantedPermissions }
        val explainedUser = byPermission.filter { !it.app.preinstalled }
        val onNames = on.map { it.app.packageName }.toSet()
        val withPermissionNames = byPermission.map { it.app.packageName }.toSet()
        report(
            "CAPABILITY $access scan_on=${on.size} truth_allow=${truth.size} match=${(onNames intersect truth).size} " +
                "only_scan_default_with_permission=$explained " +
                "default_with_permission_unexplained=${byPermission.size - explained} " +
                "only_scan_other=${(onNames - truth).size} " +
                "only_truth=${(truth - onNames - withPermissionNames).size} " +
                "truth_also_default_with_permission=${(truth intersect withPermissionNames).size} " +
                "query_lines=${output.size}",
        )
        // Step 9 follow-up 0b: where Android's "default" plus the permission gives access, split by app kind.
        report(
            "DEFAULT_WITH_PERMISSION $access user_installed=${explainedUser.size} " +
                "preinstalled=${byPermission.size - explainedUser.size}",
        )
        if (access == SpecialAccess.OVERLAY) {
            // Follow-up 0d: names to a private file only (never logged); the log and the report get the count.
            val listed = explainedUser.map { it.app.packageName }.sorted()
            File(context.filesDir, OVERLAY_FILE).writeText(listed.joinToString("\n", postfix = "\n"))
            report("OVERLAY_CHECK_LIST user_installed=${listed.size} file=$OVERLAY_FILE")
        }
    }

    private fun componentPackages(key: String): Set<String> {
        val value = shell("settings get secure $key").joinToString("").trim().takeUnless { it == "null" }
        return AppSecurityMappers.packagesInComponentList(value)
    }

    /** `dumpsys device_policy`: the admin components listed for user 0. */
    private fun deviceAdmins(): Set<String> {
        val output = shell("dumpsys device_policy")
        val start = output.indexOfFirst { "Enabled Device Admins (User 0" in it }
        if (start < 0) return emptySet()
        val end = output.drop(start + 1).indexOfFirst { "Enabled Device Admins (User" in it }
        val section = if (end < 0) output.drop(start + 1) else output.drop(start + 1).take(end)
        return section.mapNotNull { ADMIN_LINE.matchEntire(it)?.groupValues?.get(1) }.toSet()
    }

    /** `dumpsys deviceidle whitelist`: `system,<pkg>,<uid>` and `user,<pkg>,<uid>` lines (not `system-excidle`). */
    private fun batteryWhitelist(): Set<String> = shell("dumpsys deviceidle whitelist")
        .map { it.trim().split(",") }
        .filter { it.size >= 2 && (it[0] == "system" || it[0] == "user") }
        .map { it[1] }
        .toSet()

    /** The installer read by the scan against `pm list packages -3 -i` for every visible user-installed app. */
    private fun installers(scan: AppScan) {
        val truth = shell("pm list packages -3 -i --user 0").mapNotNull { INSTALLER_LINE.matchEntire(it.trim()) }
            .associate { it.groupValues[1] to it.groupValues[2].takeUnless { value -> value == "null" } }
        val user = scan.apps.filter { !it.app.preinstalled && it.app.packageName in truth }
        val match = user.count { it.app.installer.installingPackage == truth[it.app.packageName] }
        val hidden = user.count { it.app.installer.installingPackage == null && truth[it.app.packageName] != null }
        val other = user.size - match - hidden
        report("INSTALLER compared=${user.size} match=$match null_in_scan_named_by_pm=$hidden other_mismatch=$other")
    }

    private fun findings(scan: AppScan) {
        val all = scan.apps.flatMap { it.findings }
        report("FINDINGS total=${all.size} by_rule=${all.groupingBy { it.ruleId }.eachCount().toSortedMap()}")
        report("FINDINGS by_classification=${all.groupingBy { it.classification }.eachCount().toSortedMap()}")
    }

    private companion object {
        const val TAG = "NetMeterAppScanCheck"
        const val OVERLAY_FILE = "overlay-default-with-permission.txt"
        const val NANOS_PER_MILLI = 1_000_000L
        const val SETTING_ACCESSIBILITY = "enabled_accessibility_services"
        const val SETTING_LISTENERS = "enabled_notification_listeners"
        val ADMIN_LINE = Regex("""^\s{4}([^\s/]+)/\S+:$""")
        val INSTALLER_LINE = Regex("""^package:(\S+)\s+installer=(\S+)$""")
    }
}
