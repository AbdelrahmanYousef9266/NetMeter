package com.teckflame.netmeter.feature.alerts

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.WifiSecurity
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.domain.model.networksecurity.PrivateDnsStatus
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import java.time.Instant
import java.time.LocalDate

/** Alert center states built through the real rules, as `AlertSession` and the ViewModels build them. */
internal object AlertsFixtures {
    val checkedAt: Instant = Instant.parse("2026-10-12T12:00:00Z")
    val markedDay: LocalDate = LocalDate.of(2026, 10, 12)
    private const val SIGNER = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
    private val fromPlay = InstallerInfo("com.android.vending", "com.android.vending", PackageSource.UNSPECIFIED, true)
    private val fromFile = InstallerInfo(
        "com.google.android.packageinstaller",
        "com.google.android.packageinstaller",
        PackageSource.LOCAL_FILE,
        true,
    )

    private fun access(vararg on: SpecialAccess): Map<SpecialAccess, AccessState> =
        SpecialAccess.entries.associateWith { if (it in on) AccessState.ON else AccessState.OFF }

    private fun app(
        packageName: String,
        installer: InstallerInfo = fromPlay,
        specialAccess: Map<SpecialAccess, AccessState> = access(),
        debuggable: Boolean = false,
    ) = InstalledApp(
        packageName = packageName,
        uid = 10_200,
        preinstalled = false,
        installer = installer,
        signerDigests = listOf(SIGNER),
        targetSdk = 35,
        debuggable = debuggable,
        grantedPermissions = emptySet(),
        specialAccess = specialAccess,
        monitoringTool = null,
        firstInstalled = Instant.parse("2026-01-15T09:30:00Z"),
        lastUpdated = Instant.parse("2026-09-01T09:30:00Z"),
    )

    private fun scanned(app: InstalledApp): ScannedApp {
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, TestFindingRules.app.evaluate(app, source, checkedAt))
    }

    /** R-01: installed from a file, accessibility and notification access ("Review recommended"). */
    val reader = scanned(
        app(
            packageName = "com.example.reader",
            installer = fromFile,
            specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
        ),
    )

    /** R-08: a debuggable app from Google Play ("For your information"). */
    val debug = scanned(app(packageName = "com.example.debug", debuggable = true))

    /** No findings. */
    val plain = scanned(app(packageName = "com.example.plain"))

    fun ScannedApp.marked(status: FindingStatus): ScannedApp = copy(findings = findings.map { it.withStatus(status) })

    /** An open Wi-Fi network, nothing else set: NS-01 only. */
    val openWifi = NetworkSecuritySnapshot(
        transport = NetworkSecurityTransport.WIFI,
        securityType = Fact.Known(WifiSecurity.OPEN),
        validated = true,
        captivePortal = false,
        privateDns = PrivateDnsStatus.NOT_IN_USE,
        proxySet = false,
    )

    /** A WPA/WPA2 network, nothing set: no network findings. */
    val homeWifi = openWifi.copy(securityType = Fact.Known(WifiSecurity.WPA_PERSONAL))

    fun check(snapshot: NetworkSecuritySnapshot) =
        NetworkSecurityCheck(snapshot, TestFindingRules.network.evaluate(snapshot, checkedAt))

    /** The alerts of a scan of [apps] and a network check of [network]; marked findings carry [markedDay]. */
    fun alerts(vararg apps: ScannedApp, network: NetworkSecuritySnapshot? = openWifi): SecurityAlerts {
        val markedOn = apps.flatMap { it.findings }
            .filter { it.status == FindingStatus.REVIEWED || it.status == FindingStatus.DISMISSED }
            .associate { it.id to markedDay }
        val scan = AppScan(checkedAt, apps.toList(), coreComponentsLeftOut = 0, markedOn = markedOn)
        return requireNotNull(SecurityAlerts.of(scan, network?.let(::check)))
    }

    /** The list as the ViewModel shows it, "Review recommended" expanded unless [expanded] says otherwise. */
    fun state(
        alerts: SecurityAlerts,
        area: AreaFilter = AreaFilter.ALL,
        classification: ClassificationFilter = ClassificationFilter.ALL,
        expanded: Set<AlertSection> = DefaultExpandedSections,
        progress: CheckProgress = CheckProgress(),
    ) = AlertsUiState(
        content = alerts.toResult(area, classification, expanded, progress),
        area = area,
        classification = classification,
    )

    fun SecurityAlerts.app(packageName: String): Alert.AppAlert =
        alerts.filterIsInstance<Alert.AppAlert>().first { it.app.app.packageName == packageName }

    fun SecurityAlerts.network(): Alert.NetworkAlert = alerts.filterIsInstance<Alert.NetworkAlert>().first()

    /** Every app is named "Name of <package>". */
    val names: suspend (String) -> String? = { "Name of $it" }

    const val R01_SUMMARY = "Name of com.example.reader can see what's on your screen and act for you " +
        "(accessibility), and can also read your notifications."
    const val R08_SUMMARY = "Name of com.example.debug is a test (debuggable) version. Apps from app stores " +
        "normally aren't."
    const val NS01_SUMMARY = "This Wi-Fi network has no password and doesn't encrypt Wi-Fi traffic. Other people " +
        "nearby can see what isn't encrypted by the apps or websites themselves."
    const val NETWORK_SUBJECT = "The Wi-Fi network you're connected to"
    const val UNMARKABLE = "Network findings can't be marked as reviewed or dismissed: NetMeter keeps nothing that " +
        "identifies a Wi-Fi network."

    val LIMITS = listOf(
        "Without access to the full list of apps, NetMeter can't see some apps that have no icon in your app " +
            "list. Apps that offer accessibility, notification access, device admin, or VPN services are checked " +
            "even when they have no icon.",
        "NetMeter also checks how the Wi-Fi network you're connected to is set up.",
        "With Usage Access, it also compares what apps can do with how much data they sent in the background.",
        "NetMeter doesn't check when the microphone or the camera is used.",
        "No findings doesn't mean nothing is wrong. NetMeter can only check what Android lets it see.",
    )

    /** The plan's banned words (§4.3); gate 14 holds the complete list of forms. */
    val BANNED = Regex(
        "\\b(virus|malware|spyware|stalkerware|infected|hacked|hacker|spying|threat|dangerous|danger|attack|" +
            "compromised|protected)\\b|\\bis (safe|secure)\\b",
        RegexOption.IGNORE_CASE,
    )
}
