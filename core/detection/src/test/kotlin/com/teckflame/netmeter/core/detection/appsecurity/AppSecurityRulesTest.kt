package com.teckflame.netmeter.core.detection.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess.ACCESSIBILITY
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess.DEVICE_ADMIN
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess.INSTALL_UNKNOWN_APPS
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess.NOTIFICATION_ACCESS
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.EvidenceLevel
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.FindingResult
import com.teckflame.netmeter.core.domain.model.finding.FindingViolation
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.access
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.app
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData.scanTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TC-V05-003, -004, -005 (FR-APPSEC-003, FR-DETECT-001..003, RISK-007, OD-044, OD-053): rules R-01..R-09 fire,
 * do not fire, and their boundaries; only R-01 reaches Suspicious; no rule produces High Risk or Confirmed Threat;
 * every finding has an explanation of text keys and at least one user action (invariant 7).
 */
class AppSecurityRulesTest {
    private fun findings(
        app: InstalledApp,
        category: InstallSourceCategory = InstallSourceCategory.APP_STORE,
    ): Map<String, Finding> = AppSecurityRules.evaluate(app, InstallSource(category, null), scanTime)
        .associateBy { it.ruleId }

    private fun rules(app: InstalledApp, category: InstallSourceCategory = InstallSourceCategory.APP_STORE) =
        findings(app, category).keys

    private val sideloaded = InstallSourceCategory.SIDELOADED

    private fun withAccess(vararg on: SpecialAccess) = app(specialAccess = access(*on))

    @Test
    fun r01FiresOnlyWhenEveryConditionHolds() {
        val withListener = findings(withAccess(ACCESSIBILITY, NOTIFICATION_ACCESS), sideloaded).getValue("R-01")
        val withAdmin = findings(withAccess(ACCESSIBILITY, DEVICE_ADMIN), sideloaded).getValue("R-01")

        assertEquals(Classification.SUSPICIOUS, withListener.classification)
        assertEquals(Classification.SUSPICIOUS, withAdmin.classification)
        val all = withAccess(ACCESSIBILITY, NOTIFICATION_ACCESS, DEVICE_ADMIN)
        val withBoth = findings(all, sideloaded).getValue("R-01")
        assertEquals("both", withBoth.explanation.summary.args["with"])
        assertEquals("notification_access", withListener.explanation.summary.args["with"])
        assertEquals("device_admin", withAdmin.explanation.summary.args["with"])
        assertTrue(UserAction.NOTIFICATION_ACCESS_SETTINGS in withListener.explanation.recommendedActions)
        assertFalse(UserAction.NOTIFICATION_ACCESS_SETTINGS in withAdmin.explanation.recommendedActions)
    }

    @Test
    fun r01DoesNotFireWhenAnyConditionIsMissing() {
        // Each case removes one condition: install source, accessibility, both companions, not pre-installed.
        InstallSourceCategory.entries.filter { it != sideloaded }.forEach { category ->
            assertFalse(category.name, "R-01" in rules(withAccess(ACCESSIBILITY, NOTIFICATION_ACCESS), category))
        }
        assertFalse("R-01" in rules(withAccess(NOTIFICATION_ACCESS, DEVICE_ADMIN), sideloaded))
        assertFalse("R-01" in rules(withAccess(ACCESSIBILITY), sideloaded))
        val preinstalled = app(preinstalled = true, specialAccess = access(ACCESSIBILITY, NOTIFICATION_ACCESS))
        assertFalse("R-01" in rules(preinstalled, sideloaded))
    }

    /** R-01's combination already covers notification access and device admin: R-02, R-04, R-05 do not repeat it. */
    @Test
    fun r01IsNotRepeatedByOtherRules() {
        assertEquals(setOf("R-01"), rules(withAccess(ACCESSIBILITY, NOTIFICATION_ACCESS, DEVICE_ADMIN), sideloaded))
    }

    @Test
    fun r02SideloadedWithAccessibilityOnly() {
        assertEquals(setOf("R-02"), rules(withAccess(ACCESSIBILITY), sideloaded))
        // Boundary: any other install source gives R-03 instead; pre-installed never R-02.
        assertEquals(setOf("R-03"), rules(withAccess(ACCESSIBILITY), InstallSourceCategory.RESTORED))
        assertFalse("R-02" in rules(app(preinstalled = true, specialAccess = access(ACCESSIBILITY)), sideloaded))
        assertFalse("R-02" in rules(withAccess(), sideloaded))
    }

    @Test
    fun r03AccessibilityFromAnyOtherSourceNamesTheSource() {
        InstallSourceCategory.entries.filter { it != sideloaded }.forEach { category ->
            val finding = findings(withAccess(ACCESSIBILITY), category).getValue("R-03")
            assertEquals(category.name, finding.explanation.summary.args["source"])
        }
        assertFalse("R-03" in rules(withAccess(ACCESSIBILITY), sideloaded))
        assertFalse("R-03" in rules(withAccess()))
    }

    @Test
    fun r04NotificationAccess() {
        assertEquals(setOf("R-04"), rules(withAccess(NOTIFICATION_ACCESS)))
        assertEquals(setOf("R-04"), rules(withAccess(NOTIFICATION_ACCESS), sideloaded))
        // Boundary: also for pre-installed apps (shown for information).
        assertTrue("R-04" in rules(app(preinstalled = true, specialAccess = access(NOTIFICATION_ACCESS))))
        assertFalse("R-04" in rules(withAccess()))
    }

    @Test
    fun r05DeviceAdminNotPreinstalled() {
        assertEquals(setOf("R-05"), rules(withAccess(DEVICE_ADMIN)))
        assertFalse("R-05" in rules(app(preinstalled = true, specialAccess = access(DEVICE_ADMIN))))
        assertFalse("R-05" in rules(withAccess()))
    }

    @Test
    fun r06TargetSdkBelow23() {
        // OD-055 (2026-10-10): the boundary is API 23, Android 6 (runtime permissions).
        assertEquals(23, AppSecurityRules.OLD_TARGET_SDK_BELOW)
        assertEquals("22", findings(app(targetSdk = 22)).getValue("R-06").explanation.summary.args["targetSdk"])
        assertEquals("20", findings(app(targetSdk = 20)).getValue("R-06").explanation.summary.args["targetSdk"])
        // Boundary: 23 is not reported, nor 28 (reported before OD-055); pre-installed apps are not reported.
        assertFalse("R-06" in rules(app(targetSdk = 23)))
        assertFalse("R-06" in rules(app(targetSdk = 28)))
        assertFalse("R-06" in rules(app(targetSdk = 20, preinstalled = true)))
    }

    @Test
    fun r07InstallUnknownApps() {
        assertEquals(setOf("R-07"), rules(withAccess(INSTALL_UNKNOWN_APPS)))
        assertFalse("R-07" in rules(app(preinstalled = true, specialAccess = access(INSTALL_UNKNOWN_APPS))))
        // Boundary: not readable on this device → not evaluated.
        assertFalse("R-07" in rules(app(specialAccess = emptyMap())))
    }

    @Test
    fun r08Debuggable() {
        assertEquals(setOf("R-08"), rules(app(debuggable = true)))
        assertFalse("R-08" in rules(app(debuggable = true, preinstalled = true)))
        assertFalse("R-08" in rules(app(debuggable = false)))
    }

    @Test
    fun r09DeclaredMonitoringTool() {
        val finding = findings(app(monitoringTool = "child_monitoring")).getValue("R-09")

        assertEquals("child_monitoring", finding.explanation.summary.args["value"])
        // Boundary: also for pre-installed apps; a blank value is not a declaration.
        assertTrue("R-09" in rules(app(preinstalled = true, monitoringTool = "other")))
        assertFalse("R-09" in rules(app(monitoringTool = " ")))
        assertFalse("R-09" in rules(app(monitoringTool = null)))
    }

    @Test
    fun anAppWithNothingNotableHasNoFinding() {
        assertTrue(rules(app()).isEmpty())
    }

    /** Every combination of the inputs the rules read, across all install-source categories. */
    private val everyApp: List<Pair<InstalledApp, InstallSourceCategory>> by lazy {
        val accesses = listOf(ACCESSIBILITY, NOTIFICATION_ACCESS, DEVICE_ADMIN, INSTALL_UNKNOWN_APPS)
        val accessSets = (0 until (1 shl accesses.size)).map { mask ->
            accesses.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toTypedArray()
        }
        accessSets.flatMap { on ->
            listOf(false, true).flatMap { preinstalled ->
                listOf(false, true).flatMap { debuggable ->
                    listOf(22, 23).flatMap { target ->
                        listOf(null, "other").flatMap { monitoring ->
                            val app = app(
                                preinstalled = preinstalled,
                                debuggable = debuggable,
                                targetSdk = target,
                                monitoringTool = monitoring,
                                specialAccess = access(*on),
                            )
                            InstallSourceCategory.entries.map { app to it }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun noRuleProducesHighRiskOrConfirmedThreatAndOnlyR01IsSuspicious() {
        val all = everyApp.flatMap { (app, category) -> findings(app, category).values }

        assertTrue(all.isNotEmpty())
        assertTrue(all.none { it.classification == Classification.CONFIRMED_THREAT })
        assertTrue(all.none { it.classification == Classification.HIGH_RISK })
        assertTrue(all.all { it.evidenceLevel == EvidenceLevel.CAPABILITY })
        val suspicious = all.filter { it.classification == Classification.SUSPICIOUS }.map { it.ruleId }.toSet()
        assertEquals(setOf("R-01"), suspicious)
        assertTrue(all.filter { it.ruleId != "R-01" }.all { it.classification == Classification.INFORMATIONAL })
    }

    /** Invariant 7 and FR-DETECT-001, -007: actions, text keys, and the version on every finding. */
    @Test
    fun everyFindingIsExplainedWithKeysAndOffersAnAction() {
        val all = everyApp.flatMap { (app, category) -> findings(app, category).values }

        all.forEach { finding ->
            assertTrue(finding.ruleId, finding.explanation.recommendedActions.isNotEmpty())
            assertTrue(finding.explanation.summary.key.startsWith("appsec_r"))
            assertTrue(finding.explanation.whatThisDoesNotProve?.key == "appsec_does_not_prove")
            assertEquals(AppSecurityRules.all.single { it.id == finding.ruleId }.version, finding.ruleVersion)
        }
        assertEquals((1..9).map { "R-0$it" }.toSet(), all.map { it.ruleId }.toSet())
    }

    @Test
    fun suspiciousR01AlwaysHasAtLeastTwoDistinctItems() {
        val r01 = everyApp.mapNotNull { (app, category) -> findings(app, category)["R-01"] }

        assertTrue(r01.isNotEmpty())
        assertTrue(r01.all { it.evidence.distinct().size >= 2 })
    }

    /** Rule level: the model refuses a level-1 Suspicious finding with a single evidence item (decided 2026-10-09). */
    @Test
    fun modelRefusesSuspiciousRuleFindingWithOneItem() {
        val app = withAccess(ACCESSIBILITY, NOTIFICATION_ACCESS)
        val one = AppSecurityRules.evaluate(app, InstallSource(sideloaded, null), scanTime).getValue("R-01")

        val result = AppSecurityRules.create(
            R01,
            app,
            Classification.SUSPICIOUS,
            one.evidence.take(1),
            one.explanation,
            scanTime,
        )

        assertEquals(FindingResult.Rejected(FindingViolation.SINGLE_CAPABILITY_ITEM), result)
    }

    private fun List<Finding>.getValue(ruleId: String): Finding = single { it.ruleId == ruleId }
}
