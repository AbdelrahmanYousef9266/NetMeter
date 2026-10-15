package com.teckflame.netmeter.feature.appsecurity

import com.teckflame.netmeter.core.designsystem.component.VisibleLimits
import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceKind
import com.teckflame.netmeter.core.domain.model.finding.EvidenceSource
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.findingui.SettingsLink
import com.teckflame.netmeter.core.findingui.app.TextArg
import com.teckflame.netmeter.core.findingui.app.UiText
import com.teckflame.netmeter.core.findingui.app.doesNotProveText
import com.teckflame.netmeter.core.findingui.app.installSourceText
import com.teckflame.netmeter.core.findingui.app.labelRes
import com.teckflame.netmeter.core.findingui.app.nameRes
import com.teckflame.netmeter.core.findingui.app.onText
import com.teckflame.netmeter.core.findingui.app.showsSafetyNote
import com.teckflame.netmeter.core.findingui.app.summaryText
import com.teckflame.netmeter.core.findingui.app.text
import com.teckflame.netmeter.core.findingui.app.whyText
import com.teckflame.netmeter.core.findingui.appInfoLinks
import com.teckflame.netmeter.core.findingui.links
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromFile
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.fromPlay
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.noInstaller
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.teckflame.netmeter.core.designsystem.R as DesignR
import com.teckflame.netmeter.core.findingui.R as FindingR

/**
 * TC-V05-005 (key-to-string part), TC-V05-012 (logic), TC-V05-014 (links): every finding any V0.5 rule can make
 * has words for its summary, reason, and what it does not show, a label (only "For your information" and "Review
 * recommended" exist), and at least one action that opens Android's settings with App info as the fallback; the
 * list's sections; install sources by category (OD-053); access in words ("turned on"; "default" with the
 * permission is allowed, OD-054); the four visible-limit lines.
 */
class AppSecurityPresentationTest {
    private val restored = InstallerInfo("com.sec.android.easyMover", "com.sec.android.easyMover", null, true)
    private val chrome = InstallerInfo("com.android.chrome", "com.android.chrome", null, true)
    private val adb = InstallerInfo("com.android.shell", "com.android.shell", PackageSource.OTHER, true)
    private val otherInstaller = InstallerInfo("com.example.store", "com.example.store", null, false)

    /** Every combination the rules care about: 16 access sets × 7 installers × 2 × 3 × 4 = 2,688 apps. */
    private val everyApp: List<InstalledApp> = buildList {
        val toggles = listOf(
            SpecialAccess.ACCESSIBILITY,
            SpecialAccess.NOTIFICATION_ACCESS,
            SpecialAccess.DEVICE_ADMIN,
            SpecialAccess.INSTALL_UNKNOWN_APPS,
        )
        val installers = listOf(fromPlay, fromFile, noInstaller, restored, chrome, adb, otherInstaller)
        for (mask in 0 until (1 shl toggles.size)) {
            val on = toggles.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.toTypedArray()
            for (installer in installers) {
                for (debuggable in listOf(false, true)) {
                    for (sdk in listOf(20, 22, 35)) {
                        for (tool in MONITORING_VALUES) {
                            add(
                                app(
                                    packageName = "com.example.a$size",
                                    installer = installer,
                                    specialAccess = access(*on),
                                    debuggable = debuggable,
                                    targetSdk = sdk,
                                    monitoringTool = tool,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun scanned(app: InstalledApp): ScannedApp {
        val source = InstallSourceClassifier.classify(app)
        return ScannedApp(app, source, TestFindingRules.app.evaluate(app, source, scanTime))
    }

    @Test
    fun everyFindingHasWordsALabelAndAnAction() {
        val all = everyApp.map { scanned(it) }
        val findings = all.flatMap { app -> app.findings.map { app to it } }
        val rules = findings.map { it.second.ruleId }.toSet()
        assertEquals("Every rule fires somewhere", (1..9).map { "R-0$it" }.toSet(), rules)

        findings.forEach { (app, finding) ->
            val where = "${finding.ruleId} ${finding.explanation.summary}"
            assertNotNull("summary of $where", finding.summaryText(app))
            assertNotNull("why of $where", finding.whyText())
            assertNotNull("does-not-show of $where", finding.doesNotProveText())
            assertNotNull("label of $where", finding.classification.labelRes())
            assertTrue("at least one action: $where", finding.explanation.recommendedActions.isNotEmpty())
            finding.evidence.forEach { item -> item.text(app) }
        }
    }

    @Test
    fun onlyTheTwoV05LabelsExistAndOnlyR01ReviewRecommended() {
        assertEquals(FindingR.string.feature_appsecurity_label_informational, Classification.INFORMATIONAL.labelRes())
        assertEquals(FindingR.string.feature_appsecurity_label_suspicious, Classification.SUSPICIOUS.labelRes())
        assertNull(Classification.NORMAL.labelRes())
        assertNull(Classification.HIGH_RISK.labelRes())
        assertNull(Classification.CONFIRMED_THREAT.labelRes())

        val findings = everyApp.flatMap { scanned(it).findings }
        val suspicious = findings.filter { it.classification == Classification.SUSPICIOUS }
        assertTrue(suspicious.isNotEmpty())
        assertEquals(setOf("R-01"), suspicious.map { it.ruleId }.toSet())
        assertTrue(findings.all { it.classification <= Classification.SUSPICIOUS })
    }

    @Test
    fun r01SummaryNamesTheCombination() {
        fun summary(vararg on: SpecialAccess): Int {
            val app = scanned(app(installer = fromFile, specialAccess = access(SpecialAccess.ACCESSIBILITY, *on)))
            return app.findings.single { it.ruleId == "R-01" }.summaryText(app)!!.id
        }

        assertEquals(
            FindingR.string.feature_appsecurity_r01_summary_notifications,
            summary(SpecialAccess.NOTIFICATION_ACCESS),
        )
        assertEquals(FindingR.string.feature_appsecurity_r01_summary_device_admin, summary(SpecialAccess.DEVICE_ADMIN))
        assertEquals(
            FindingR.string.feature_appsecurity_r01_summary_both,
            summary(SpecialAccess.NOTIFICATION_ACCESS, SpecialAccess.DEVICE_ADMIN),
        )
    }

    @Test
    fun r06NamesTheAndroidVersionOrTheApiLevel() {
        val old = scanned(app(targetSdk = 22)).let { app -> app.findings.single().summaryText(app)!! }
        assertEquals(FindingR.string.feature_appsecurity_r06_summary, old.id)
        assertEquals(TextArg.Plain("5.1"), old.args[1])

        val older = scanned(app(targetSdk = 20)).let { app -> app.findings.single().summaryText(app)!! }
        assertEquals(FindingR.string.feature_appsecurity_r06_summary_api, older.id)
        assertEquals(TextArg.Plain("20"), older.args[1])
    }

    @Test
    fun r09NamesTheDeclaredKind() {
        fun kind(value: String) = scanned(app(monitoringTool = value)).let { app ->
            ((app.findings.single().summaryText(app)!!.args[1] as TextArg.Text).text.id)
        }
        assertEquals(FindingR.string.feature_appsecurity_r09_parental, kind("child_monitoring"))
        assertEquals(FindingR.string.feature_appsecurity_r09_employee, kind("enterprise_management"))
        assertEquals(FindingR.string.feature_appsecurity_r09_monitoring, kind("other"))
    }

    @Test
    fun safetyNoteOnlyForR01AndR09() {
        val withNote = everyApp.flatMap { scanned(it).findings }.filter { it.showsSafetyNote }.map { it.ruleId }
            .toSet()
        assertEquals(setOf("R-01", "R-09"), withNote)
    }

    @Test
    fun installSourceByCategoryNeverCallsRestoredOrUnknownAStore() {
        fun text(installer: InstallerInfo, packageName: String = "com.example.app", preinstalled: Boolean = false) =
            scanned(app(packageName = packageName, installer = installer, preinstalled = preinstalled))
                .installSourceText()
        fun named(id: Int, name: Int) = UiText(id, listOf(TextArg.Text(UiText(name))))

        assertEquals(
            named(
                FindingR.string.feature_appsecurity_source_store,
                FindingR.string.feature_appsecurity_store_google_play,
            ),
            text(fromPlay),
        )
        assertEquals(UiText(FindingR.string.feature_appsecurity_source_restored), text(restored))
        assertEquals(UiText(FindingR.string.feature_appsecurity_source_unknown), text(noInstaller))
        assertEquals(
            UiText(FindingR.string.feature_appsecurity_source_preinstalled),
            text(fromPlay, preinstalled = true),
        )
        assertEquals(
            named(FindingR.string.feature_appsecurity_source_web, FindingR.string.feature_appsecurity_browser_chrome),
            text(chrome),
        )
        assertEquals(
            UiText(FindingR.string.feature_appsecurity_source_web_unnamed),
            text(noInstaller, packageName = "org.chromium.webapk.a1"),
        )
        assertEquals(UiText(FindingR.string.feature_appsecurity_source_file_usb), text(adb))
        assertEquals(
            UiText(FindingR.string.feature_appsecurity_source_file_by, listOf(TextArg.InstallerName)),
            text(fromFile),
        )
        val fileNoInstaller = InstallerInfo(null, null, PackageSource.LOCAL_FILE, null)
        assertEquals(UiText(FindingR.string.feature_appsecurity_source_file), text(fileNoInstaller))

        val storeWords =
            setOf(
                FindingR.string.feature_appsecurity_source_store,
                FindingR.string.feature_appsecurity_source_store_unnamed,
            )
        listOf(restored, noInstaller).forEach { assertTrue(text(it).id !in storeWords) }
        val unnamedStore = ScannedApp(app(), InstallSource(InstallSourceCategory.APP_STORE, null), emptyList())
        assertEquals(UiText(FindingR.string.feature_appsecurity_source_store_unnamed), unnamedStore.installSourceText())
    }

    @Test
    fun sectionsSortAppsByTheirMostSeriousActiveFinding() {
        val suspicious = scanned(
            app(
                packageName = "com.example.b",
                installer = fromFile,
                specialAccess = access(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS),
                debuggable = true,
            ),
        )
        val informational = scanned(app(packageName = "com.example.a", debuggable = true))
        val none = scanned(app(packageName = "com.example.c"))
        val reviewedFinding = scanned(app(packageName = "com.example.d", targetSdk = 22)).let { app ->
            app.copy(findings = app.findings.map { it.withStatus(FindingStatus.REVIEWED) })
        }
        val dismissedFinding = scanned(app(packageName = "com.example.e", debuggable = true)).let { app ->
            app.copy(findings = app.findings.map { it.withStatus(FindingStatus.DISMISSED) })
        }

        val sections = AppScan(scanTime, listOf(suspicious, informational, none, reviewedFinding, dismissedFinding), 3)
            .toSections()

        assertEquals(listOf("com.example.b"), sections.reviewRecommended.map { it.packageName })
        assertEquals("R-01", sections.reviewRecommended.single().top!!.ruleId)
        assertEquals(listOf("com.example.a"), sections.forYourInformation.map { it.packageName })
        assertEquals(listOf("com.example.c"), sections.noFindings.map { it.packageName })
        assertEquals(listOf("R-06"), sections.reviewed.map { it.finding.ruleId })
        assertEquals(listOf("R-08"), sections.dismissed.map { it.finding.ruleId })
        assertTrue(sections.hasMarks)
        assertTrue(!sections.noFindingsAtAll)
    }

    @Test
    fun noFindingsAtAll() {
        val sections = AppScan(scanTime, listOf(scanned(app())), 0).toSections()

        assertTrue(sections.noFindingsAtAll)
        assertTrue(!sections.hasMarks)
        assertEquals(1, sections.noFindings.size)
    }

    /** V0.7 step 11c: a scan that couldn't read every app is never "No findings"; the count reaches the screen. */
    @Test
    fun aPartialScanIsNeverNoFindings() {
        val sections = AppScan(scanTime, listOf(scanned(app())), 0, incompleteApps = 2).toSections()

        assertTrue(!sections.noFindingsAtAll)
        assertEquals(2, sections.incompleteApps)
    }

    @Test
    fun accessLinesShowDefaultWithPermissionAsAllowed() {
        val states = access(SpecialAccess.ACCESSIBILITY) +
            (SpecialAccess.OVERLAY to AccessState.DEFAULT_WITH_PERMISSION) +
            (SpecialAccess.USAGE_ACCESS to AccessState.NOT_AVAILABLE)
        val app = app(
            specialAccess = states,
            granted = setOf("android.permission.CAMERA", "android.permission.ACCESS_BACKGROUND_LOCATION"),
        )

        val detail = AppScan(scanTime, listOf(scanned(app)), 0).detailOf(app.packageName)!!

        assertEquals(
            listOf(
                AccessLine.On(SpecialAccess.ACCESSIBILITY),
                AccessLine.NotAvailable(SpecialAccess.USAGE_ACCESS),
                AccessLine.On(SpecialAccess.OVERLAY),
                AccessLine.Permission(PermissionGroup.CAMERA),
                AccessLine.Permission(PermissionGroup.BACKGROUND_LOCATION),
            ),
            detail.access,
        )
        assertNull(AppScan(scanTime, emptyList(), 0).detailOf(app.packageName))
    }

    @Test
    fun settingsAccessIsTurnedOnAndAppOpsAreAllowed() {
        listOf(SpecialAccess.ACCESSIBILITY, SpecialAccess.NOTIFICATION_ACCESS, SpecialAccess.DEVICE_ADMIN).forEach {
            assertEquals(TextArg.Text(UiText(FindingR.string.feature_appsecurity_turned_on)), it.onText().args[1])
        }
        listOf(SpecialAccess.USAGE_ACCESS, SpecialAccess.OVERLAY, SpecialAccess.INSTALL_UNKNOWN_APPS).forEach {
            assertEquals(TextArg.Text(UiText(FindingR.string.feature_appsecurity_allowed)), it.onText().args[1])
        }
        assertEquals(UiText(FindingR.string.feature_appsecurity_offers_vpn), SpecialAccess.VPN_SERVICE.onText())
        SpecialAccess.entries.forEach { it.nameRes() }
        PermissionGroup.entries.forEach { it.nameRes() }
        EvidenceSource.entries.forEach { it.nameRes() }
    }

    @Test
    fun evidenceItemsInWords() {
        val app = scanned(app(targetSdk = 22, debuggable = true, monitoringTool = "other"))
        val byKind = app.findings.flatMap { it.evidence }.associateBy { it.kind }

        assertEquals(
            UiText(FindingR.string.feature_appsecurity_evidence_target_sdk, listOf(TextArg.Plain("22"))),
            byKind.getValue(EvidenceKind.TARGET_SDK).text(app),
        )
        assertEquals(
            UiText(FindingR.string.feature_appsecurity_evidence_debuggable),
            byKind.getValue(EvidenceKind.DEBUGGABLE).text(app),
        )
        assertEquals(
            FindingR.string.feature_appsecurity_evidence_monitoring,
            byKind.getValue(EvidenceKind.MONITORING_TOOL_DECLARED).text(app).id,
        )
    }

    @Test
    fun everyActionOpensAndroidSettingsWithAppInfoLast() {
        // V0.9 step 8: "Reset what NetMeter learned" is NetMeter's own action (a confirmation), not a settings page.
        assertEquals(emptyList<SettingsLink>(), UserAction.RESET_BASELINE.links())
        UserAction.entries.filter { it != UserAction.RESET_BASELINE }.forEach { action ->
            val links = action.links()
            assertEquals("$action falls back to App info", appInfoLinks.single(), links.last())
            action.labelRes()
        }
        assertEquals(
            listOf("android.settings.ACCESSIBILITY_SETTINGS", "android.settings.APPLICATION_DETAILS_SETTINGS"),
            UserAction.ACCESSIBILITY_SETTINGS.links().map { it.action },
        )
        assertEquals(
            "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS",
            UserAction.NOTIFICATION_ACCESS_SETTINGS.links().first().action,
        )
        assertEquals(
            SettingsLink("android.settings.MANAGE_UNKNOWN_APP_SOURCES", forApp = true),
            UserAction.INSTALL_UNKNOWN_APPS_SETTINGS.links().first(),
        )
        assertEquals(
            SettingsLink("android.settings.APPLICATION_DETAILS_SETTINGS", forApp = true),
            appInfoLinks.single(),
        )
    }

    @Test
    fun visibleLimitsAreExactlyTheFourApprovedLines() {
        assertEquals(
            listOf(
                DesignR.string.core_designsystem_limits_profiles,
                DesignR.string.core_designsystem_limits_visibility,
                DesignR.string.core_designsystem_limits_no_findings,
                DesignR.string.core_designsystem_limits_core,
            ),
            VisibleLimits.lines,
        )
    }

    private companion object {
        val MONITORING_VALUES = listOf(null, "child_monitoring", "enterprise_management", "other")
    }
}
