package com.teckflame.netmeter

import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.domain.model.ProductAreaId
import com.teckflame.netmeter.core.domain.model.alerts.Alert
import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import com.teckflame.netmeter.core.domain.model.finding.FindingStatus
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.NetworkSecuritySession
import com.teckflame.netmeter.feature.alerts.AlertsTestTags
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/**
 * V0.7 step 11 phone check (plan §18.4; TC-V07-011, -013 on the phone; OD-072). Runs inside NetMeter's process on the
 * real Hilt graph and the real screens: opens Security Alerts from the dashboard card and measures the **cold** time
 * to first content (a new process for every `am instrument`; no check has run before the card is opened, so the
 * alert center's own app scan is in the time). Then waits for the network check, reads the alert center's counts
 * from the sessions, goes Back, and checks that the dashboard card shows the same counts.
 *
 * Writes **counts only** to `files/phonecheck/v07-step11-<run>.txt` of NetMeter: no package name, app name, finding
 * id, or network name. Runs only with `-e runPhoneCheck V07-11` (never in a full test run). Like opening Security
 * Alerts, the scan removes marks that no longer apply; it writes nothing else, and it marks nothing.
 */
@HiltAndroidTest
class AlertCenterPhoneCheckTest {
    /** Outermost (step 11d): a skipped check builds no Hilt graph and launches no activity. */
    @get:Rule(order = 0)
    val phoneCheck = PhoneCheckRule("V07-11")

    @get:Rule(order = 1)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 2)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var appScanSession: AppScanSession

    @Inject
    lateinit var networkSecuritySession: NetworkSecuritySession

    private val arguments = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun scrollToCard(): String {
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val card = DashboardTestTags.productAreaCard(ProductAreaId.SECURITY_ALERTS)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(card))
        return card
    }

    @Test
    fun alertCenterOnThePhone() {
        assertNull("no check before the alert center opens (OD-072)", appScanSession.latest.value)
        val card = scrollToCard()
        val start = SystemClock.elapsedRealtime()
        composeRule.onNodeWithTag(card).performClick()
        composeRule.waitUntil(WAIT_MILLIS) { appScanSession.latest.value != null }
        composeRule.waitForIdle()
        val firstContentMs = SystemClock.elapsedRealtime() - start
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithTag(AlertsTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val network = runCatching {
            composeRule.waitUntil(WAIT_MILLIS) { networkSecuritySession.latest.value != null }
            SystemClock.elapsedRealtime() - start
        }
        composeRule.waitForIdle()
        val alerts = requireNotNull(SecurityAlerts.of(appScanSession.latest.value, networkSecuritySession.latest.value))

        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        val cardText = composeRule.onNodeWithTag(scrollToCard()).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

        val lines = listOf(
            "v07-step11 run=${arguments.getString("run") ?: "default"} api=${android.os.Build.VERSION.SDK_INT}",
            "coldFirstContentMs=$firstContentMs networkCheckMs=${network.getOrNull() ?: "none"} " +
                "onWifi=${alerts.onWifi}",
            "center reviewRecommended=${alerts.reviewRecommended} forYourInformation=${alerts.forYourInformation} " +
                "reviewed=${alerts.reviewed} dismissed=${alerts.dismissed}",
            "center apps=${alerts.alerts.count { it is Alert.AppAlert }} " +
                "network=${alerts.alerts.count { it is Alert.NetworkAlert }}",
            "center c02.active=${alerts.count("C-02", FindingStatus.ACTIVE)} c02.all=${alerts.count("C-02", null)} " +
                "r08=${alerts.count("R-08", null)}",
            "testApk.visible=${testApkVisible()}",
            "card ${cardCounts(cardText)}",
        )
        File(context.filesDir, "phonecheck").apply { mkdirs() }
            .resolve("v07-step11-${arguments.getString("run") ?: "default"}.txt")
            .writeText(lines.joinToString("\n", postfix = "\n"))

        // The card shows the alert center's counts (UI-SCR-001 V0.7): no other numbers.
        assertEquals(expectedCard(alerts), cardCounts(cardText))
    }

    private fun SecurityAlerts.count(rule: String, status: FindingStatus?): Int =
        alerts.count { it.finding.ruleId == rule && (status == null || it.finding.status == status) }

    private fun testApkVisible(): Boolean {
        val testApk = InstrumentationRegistry.getInstrumentation().context.packageName
        return appScanSession.latest.value?.apps.orEmpty().any { it.app.packageName == testApk }
    }

    /** The card's counts as "review=… info=… marked=…" (0 when the card leaves the line out). */
    private fun cardCounts(text: String): String {
        fun count(prefix: String) = Regex("${Regex.escape(prefix)} \\((\\d+)\\)").find(text)?.groupValues?.get(1) ?: "0"
        return "review=${count("Review recommended")} info=${count("For your information")} " +
            "marked=${count("Reviewed or dismissed")}"
    }

    private fun expectedCard(alerts: SecurityAlerts): String =
        "review=${alerts.reviewRecommended} info=${alerts.forYourInformation} " +
            "marked=${alerts.reviewed + alerts.dismissed}"

    private companion object {
        const val WAIT_MILLIS = 30_000L
    }
}
