package com.teckflame.netmeter.core.data.appsecurity

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.source.appsecurity.AppSecurityMappers
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceItem
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.Finding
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
 * TC-V05-019 (V0.5 Plan §4.4, OD-044, OD-010): the false-positive review on the reference phone. Runs the real scan
 * and rule set (marks ignored: every finding is listed, whatever the user marked) and writes, to
 * [REPORT] in the test APK's **private** storage, one block per finding: rule, classification, package name, and
 * every fact the finding states, each with an automatic check against the instrumentation shell's ground truth
 * (`settings`, `dumpsys`, `appops`, `pm`) where one exists, and the Settings path and adb command for the check by
 * hand. The file is **local only** (pulled with `run-as` into `Claude outputs\`, never committed); the log and the
 * summary lines carry counts only (PRIV-CTRL-014). Runs only with `runFalsePositiveReview=true`; CI never runs it.
 */
@RunWith(AndroidJUnit4::class)
class AppSecurityReviewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Before
    fun requested() {
        assumeTrue(
            "Run with -e runFalsePositiveReview true",
            InstrumentationRegistry.getArguments().getString("runFalsePositiveReview") == "true",
        )
    }

    @Test
    fun writeTheReview() = runBlocking {
        val repository = DefaultInstalledAppsRepository(
            AndroidPackageInventorySource(context),
            AndroidSpecialAccessSource(context),
            Dispatchers.IO,
        )
        val scanApps = ScanAppsUseCase(
            repository,
            InMemoryFindingMarks(),
            AndroidClock(),
            TestFindingRules.app,
            TestFindingRules.correlation,
            FakeBackgroundHistorySource(),
        )
        val scan = (scanApps() as DomainResult.Success).value
        val truth = GroundTruth(::shell)
        val blocks = scan.apps.flatMap { app -> app.findings.map { finding -> app to finding } }
            .sortedWith(compareBy({ it.second.ruleId }, { it.first.app.packageName }))
            .mapIndexed { index, (app, finding) -> review(index + 1, app, finding, truth) }
        val summary = summary(scan, blocks)
        summary.forEach { Log.i(TAG, it) }
        val body = blocks.flatMap { it.lines }
        File(context.filesDir, REPORT).writeText((summary + "" + body).joinToString("\n", postfix = "\n"))
    }

    private fun shell(command: String): List<String> {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readLines() }
    }

    /** One finding's block and its fact counts. */
    private class Block(val lines: List<String>, val finding: Finding, val facts: List<Fact>)

    private fun review(number: Int, scanned: ScannedApp, finding: Finding, truth: GroundTruth): Block {
        val app = scanned.app
        val facts = finding.evidence.map { fact(it, scanned, truth) } +
            listOfNotNull(notPreinstalledFact(finding, scanned, truth))
        val lines = listOf(
            "FINDING $number | ${finding.ruleId} | ${finding.classification} | ${app.packageName} | " +
                "preinstalled=${app.preinstalled}",
        ) + facts.flatMap { it.lines() }
        return Block(lines, finding, facts)
    }

    private fun fact(item: EvidenceItem, scanned: ScannedApp, truth: GroundTruth): Fact {
        val pkg = scanned.app.packageName
        return when (item.kind) {
            EvidenceKind.SPECIAL_ACCESS_ENABLED -> accessFact(item.detail["access"].orEmpty(), pkg, truth)

            EvidenceKind.INSTALL_SOURCE -> installSourceFact(scanned, truth)

            EvidenceKind.TARGET_SDK -> {
                val seen = truth.targetSdk(pkg)
                Fact(
                    "target SDK ${item.detail["targetSdk"]}",
                    check(seen == item.detail["targetSdk"], "dumpsys targetSdk=$seen"),
                    "no Settings page",
                    "& \$adb shell dumpsys package $pkg | Select-String 'targetSdk'",
                )
            }

            EvidenceKind.DEBUGGABLE -> Fact(
                "debuggable (test build)",
                check(truth.debuggable(pkg), "dumpsys pkgFlags DEBUGGABLE=${truth.debuggable(pkg)}"),
                "no Settings page",
                "& \$adb shell dumpsys package $pkg | Select-String 'pkgFlags'",
            )

            EvidenceKind.MONITORING_TOOL_DECLARED -> Fact(
                "declares isMonitoringTool=${item.detail["value"]}",
                "manual (meta-data is not shown by dumpsys)",
                "no Settings page",
                "pull the APK (& \$adb shell pm path $pkg) and run aapt2 dump xmltree --file AndroidManifest.xml " +
                    "base.apk | Select-String isMonitoringTool -Context 0,2",
            )

            EvidenceKind.PERMISSION_GRANTED -> Fact(
                "permission granted ${item.detail}",
                "manual",
                "Settings › Apps › (app) › Permissions",
                "& \$adb shell dumpsys package $pkg | Select-String 'granted=true'",
            )

            // Network evidence (V0.6) belongs to Network Security findings; app findings never carry it.
            EvidenceKind.WIFI_SECURITY_TYPE,
            EvidenceKind.CAPTIVE_PORTAL,
            EvidenceKind.HTTP_PROXY,
            -> Fact("network evidence ${item.kind}", "not an app fact", "no Settings page", "none")

            // V0.7 correlation evidence (C-01/C-02): from NetMeter's history, not a Settings fact. This review has no
            // history (no Usage Access in its scan), so it never meets these; the phone check counts them.
            EvidenceKind.BACKGROUND_DATA,
            EvidenceKind.CAPABILITY_BEHAVIOUR_CORRELATION,
            -> Fact("correlation evidence ${item.kind}", "from NetMeter's history", "no Settings page", "none")
        }
    }

    /**
     * The install source: the category and the raw installer inputs. An installer that `pm` names but NetMeter
     * cannot see (a hidden pre-installed installer, probe P13) is UNKNOWN by design, so it is not a wrong fact.
     */
    private fun installSourceFact(scanned: ScannedApp, truth: GroundTruth): Fact {
        val pkg = scanned.app.packageName
        val installer = scanned.app.installer
        val claimed = "category=${scanned.installSource.category} installer=${installer.installingPackage} " +
            "initiating=${installer.initiatingPackage} packageSource=${installer.packageSource}"
        val seen = truth.installer(pkg)
        val auto = when {
            seen == installer.installingPackage -> "MATCH (pm -i installer=$seen)"

            installer.installingPackage == null ->
                "MATCH (installer hidden from NetMeter, pm names one; UNKNOWN by design)"

            else -> "MISMATCH (pm -i installer=$seen)"
        }
        return Fact(
            "install source: $claimed",
            auto,
            "Settings › Apps › (app) › App details in store (\"App installed from …\", if shown)",
            "& \$adb shell pm list packages -i --user 0 $pkg ; & \$adb shell dumpsys package $pkg | " +
                "Select-String 'installerPackageName|initiatingPackageName|packageSource'",
        )
    }

    private fun accessFact(access: String, pkg: String, truth: GroundTruth): Fact = when (access) {
        SpecialAccess.ACCESSIBILITY.name -> Fact(
            "accessibility service turned on",
            check(pkg in truth.accessibility, "enabled_accessibility_services"),
            "Settings › Accessibility › Installed apps (the app's switch is on)",
            "& \$adb shell settings get secure enabled_accessibility_services",
        )

        SpecialAccess.NOTIFICATION_ACCESS.name -> Fact(
            "notification access turned on",
            check(pkg in truth.listeners, "enabled_notification_listeners"),
            "Settings › Apps › Special access › Notification read, reply and control (the app is allowed)",
            "& \$adb shell settings get secure enabled_notification_listeners",
        )

        SpecialAccess.DEVICE_ADMIN.name -> Fact(
            "device admin active",
            check(pkg in truth.admins, "dumpsys device_policy (user 0)"),
            "Settings › Security and privacy › More security settings › Device admin apps (the app is on)",
            "& \$adb shell dumpsys device_policy",
        )

        SpecialAccess.INSTALL_UNKNOWN_APPS.name -> Fact(
            "allowed to install unknown apps",
            check(truth.installAllowed(pkg), "appops REQUEST_INSTALL_PACKAGES"),
            "Settings › Apps › Special access › Install unknown apps (the app is allowed)",
            "& \$adb shell appops get --user 0 $pkg REQUEST_INSTALL_PACKAGES",
        )

        else -> Fact("special access $access", "manual", "Settings › Apps › Special access", "—")
    }

    /** Every rule except R-03, R-04, and R-09 applies only to apps that are not pre-installed. */
    private fun notPreinstalledFact(finding: Finding, scanned: ScannedApp, truth: GroundTruth): Fact? {
        if (finding.ruleId in RULES_FOR_PREINSTALLED_TOO) return null
        val pkg = scanned.app.packageName
        return Fact(
            "not pre-installed (user-installed)",
            check(pkg in truth.userInstalled, "pm list packages -3"),
            "Settings › Apps › (app): has an Uninstall button",
            "& \$adb shell pm list packages -3 --user 0 $pkg",
        )
    }

    private fun check(matches: Boolean, against: String) = if (matches) "MATCH ($against)" else "MISMATCH ($against)"

    private fun summary(scan: AppScan, blocks: List<Block>): List<String> {
        val userInstalled = scan.apps.count { !it.app.preinstalled }
        // R-01 makes at most one finding per app, so Review recommended findings are also apps.
        val review = blocks.count { it.finding.classification == Classification.SUSPICIOUS }
        val facts = blocks.flatMap { it.facts }
        val percent = if (userInstalled == 0) 0.0 else review * PERCENT / userInstalled
        return listOf(
            "SUMMARY apps_scanned=${scan.apps.size} user_installed_scanned=$userInstalled " +
                "core_left_out=${scan.coreComponentsLeftOut}",
            "SUMMARY findings=${blocks.size} " +
                "by_rule=${blocks.groupingBy { it.finding.ruleId }.eachCount().toSortedMap()}",
            "SUMMARY by_classification=${blocks.groupingBy { it.finding.classification }.eachCount().toSortedMap()}",
            "SUMMARY review_recommended=$review (${"%.1f".format(percent)}% of user-installed scanned apps)",
            "SUMMARY facts=${facts.size} auto_match=${facts.count { it.auto.startsWith("MATCH") }} " +
                "auto_mismatch=${facts.count { it.auto.startsWith("MISMATCH") }} " +
                "manual_only=${facts.count { it.auto.startsWith("manual") }}",
        )
    }

    /** One stated fact: what the finding says, the automatic check, and how to check it by hand. */
    private class Fact(val claim: String, val auto: String, val settings: String, val adb: String) {
        fun lines() = listOf("  FACT $claim | auto: $auto", "    settings: $settings", "    adb: $adb")
    }

    /** Ground truth from the instrumentation shell, read once per list and per package on demand. */
    private class GroundTruth(private val shell: (String) -> List<String>) {
        val accessibility = components("enabled_accessibility_services")
        val listeners = components("enabled_notification_listeners")
        val admins = deviceAdmins()
        val userInstalled = packages("pm list packages -3 --user 0")
        private val installers = shell("pm list packages -3 -i --user 0")
            .mapNotNull { INSTALLER.matchEntire(it.trim()) }
            .associate { it.groupValues[1] to it.groupValues[2].takeUnless { value -> value == "null" } }

        fun installer(pkg: String): String? = installers[pkg]
            ?: shell("pm list packages -i --user 0 $pkg").mapNotNull { INSTALLER.matchEntire(it.trim()) }
                .firstOrNull { it.groupValues[1] == pkg }?.groupValues?.get(2)?.takeUnless { it == "null" }

        fun targetSdk(pkg: String): String? =
            dumpsys(pkg).firstNotNullOfOrNull { TARGET_SDK.find(it)?.groupValues?.get(1) }

        fun debuggable(pkg: String): Boolean = dumpsys(pkg).any { "pkgFlags" in it && "DEBUGGABLE" in it }

        fun installAllowed(pkg: String): Boolean =
            shell("appops get --user 0 $pkg REQUEST_INSTALL_PACKAGES").any { "allow" in it }

        private val dumps = mutableMapOf<String, List<String>>()

        private fun dumpsys(pkg: String) = dumps.getOrPut(pkg) { shell("dumpsys package $pkg") }

        private fun components(key: String): Set<String> {
            val value = shell("settings get secure $key").joinToString("").trim().takeUnless { it == "null" }
            return AppSecurityMappers.packagesInComponentList(value)
        }

        private fun packages(command: String): Set<String> = shell(command).map { it.trim() }
            .filter { it.startsWith("package:") }.map { it.removePrefix("package:").trim() }.toSet()

        private fun deviceAdmins(): Set<String> {
            val output = shell("dumpsys device_policy")
            val start = output.indexOfFirst { "Enabled Device Admins (User 0" in it }
            if (start < 0) return emptySet()
            val rest = output.drop(start + 1)
            val end = rest.indexOfFirst { "Enabled Device Admins (User" in it }
            return (if (end < 0) rest else rest.take(end)).mapNotNull { ADMIN.matchEntire(it)?.groupValues?.get(1) }
                .toSet()
        }
    }

    private companion object {
        const val TAG = "NetMeterReview"
        const val REPORT = "false-positive-review.txt"
        const val PERCENT = 100.0
        val RULES_FOR_PREINSTALLED_TOO = setOf("R-03", "R-04", "R-09")
        val INSTALLER = Regex("""^package:(\S+)\s+installer=(\S+)$""")
        val TARGET_SDK = Regex("""targetSdk=(\d+)""")
        val ADMIN = Regex("""^\s{4}([^\s/]+)/\S+:$""")
    }
}
