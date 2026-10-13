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
import com.teckflame.netmeter.feature.appsecurity.AppSecurityTestTags
import com.teckflame.netmeter.feature.dashboard.DashboardTestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.concurrent.thread

/**
 * V0.7 step 11 phone check (plan §18.4; TC-V07-011, -013 on the phone; OD-072). Runs inside NetMeter's process on the
 * real Hilt graph and the real screens: opens Security Alerts from the dashboard card and measures the **cold** time
 * to first content (a new process for every `am instrument`; no check has run before the card is opened, so the
 * alert center's own app scan is in the time). Then waits for the network check, reads the alert center's counts
 * from the sessions, goes Back, and checks that the dashboard card shows the same counts.
 *
 * Step 11e (plan §18.5): the time is broken down, in ms after the tap: the screen's list composed (sampled through
 * Compose, so about one frame late), the first `scan` call, the scan's own start and end with its inventory,
 * history-read, and marks-read durations (`AppScan.timings`), the app result and the network result (sampled on a
 * background thread every 5 ms, never waiting for the UI), the first frame after the app result, and how many times
 * `scan` was called. [appSecurityOnThePhone] measures App Security the same way, for comparison. Run each method in
 * its own `am instrument` (`#method`), so each is cold.
 *
 * Writes **counts and milliseconds only** to `files/phonecheck/v07-step11e-<screen>-<run>.txt` of NetMeter: no package
 * name, app name, finding id, or network name. Runs only with `-e runPhoneCheck V07-11` ([PhoneCheckRule]). Like
 * opening the screens, the scan removes marks that no longer apply; it writes nothing else, and it marks nothing.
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

    private fun scrollToCard(area: ProductAreaId): String {
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithTag(DashboardTestTags.LIST).fetchSemanticsNodes().isNotEmpty()
        }
        val card = DashboardTestTags.productAreaCard(area)
        composeRule.onNodeWithTag(DashboardTestTags.LIST).performScrollToNode(hasTestTag(card))
        return card
    }

    /** The first time (ms after [start]) each probe was true, sampled on its own thread every 5 ms. */
    private class Sampler(private val start: Long, private val probes: Map<String, () -> Boolean>) {
        val firstSeen = ConcurrentHashMap<String, Long>()

        @Volatile
        private var running = true

        private val worker = thread(isDaemon = true, name = "phonecheck-sampler") {
            while (running) {
                probes.forEach { (name, probe) ->
                    if (!firstSeen.containsKey(name) && probe()) firstSeen[name] = SystemClock.elapsedRealtime() - start
                }
                Thread.sleep(SAMPLE_MILLIS)
            }
        }

        fun stop() {
            running = false
            worker.join()
        }

        fun line(): String = probes.keys.joinToString(" ") { "$it=${firstSeen[it] ?: "none"}" }
    }

    /**
     * Taps [card] and measures until the app scan's result is on screen ([listTag] is the screen's list). Returns
     * the lines of the breakdown; the sampler keeps running until [after] has run (for the network result).
     */
    private fun measure(card: String, listTag: String, after: () -> Unit = {}): List<String> {
        val callsBefore = appScanSession.scanCalls
        val start = SystemClock.elapsedRealtime()
        val sampler = Sampler(
            start,
            linkedMapOf(
                "scanCalledMs" to { appScanSession.scanCalls > callsBefore },
                "appResultMs" to { appScanSession.latest.value != null },
                "networkResultMs" to { networkSecuritySession.latest.value != null },
            ),
        )
        composeRule.onNodeWithTag(card).performClick()
        var listComposed: Long? = null
        composeRule.waitUntil(WAIT_MILLIS) {
            if (listComposed == null && composeRule.onAllNodesWithTag(listTag).fetchSemanticsNodes().isNotEmpty()) {
                listComposed = SystemClock.elapsedRealtime() - start
            }
            appScanSession.latest.value != null
        }
        composeRule.waitForIdle()
        val firstContentMs = SystemClock.elapsedRealtime() - start
        val callsAtFirstContent = appScanSession.scanCalls - callsBefore
        after()
        sampler.stop()
        val timings = appScanSession.latest.value?.timings
        return listOf(
            "tap listComposedMs=${listComposed ?: "none"} firstContentMs=$firstContentMs",
            "sampled ${sampler.line()}",
            "scan startMs=${timings?.let { it.startedAt - start } ?: "none"} " +
                "endMs=${timings?.let { it.finishedAt - start } ?: "none"} " +
                "totalMs=${timings?.let { it.finishedAt - it.startedAt } ?: "none"} " +
                "inventoryMs=${timings?.inventoryMs ?: "none"} historyReadMs=${timings?.historyReadMs ?: "none"} " +
                "marksReadMs=${timings?.marksReadMs ?: "none"}",
            "scanCalls atFirstContent=$callsAtFirstContent atEnd=${appScanSession.scanCalls - callsBefore}",
        )
    }

    private fun write(screen: String, lines: List<String>) {
        val run = arguments.getString("run") ?: "default"
        val header = "v07-step11e $screen run=$run api=${android.os.Build.VERSION.SDK_INT}"
        File(context.filesDir, "phonecheck").apply { mkdirs() }
            .resolve("v07-step11e-$screen-$run.txt")
            .writeText((listOf(header) + lines).joinToString("\n", postfix = "\n"))
    }

    @Test
    fun alertCenterOnThePhone() {
        assertNull("no check before the alert center opens (OD-072)", appScanSession.latest.value)
        val card = scrollToCard(ProductAreaId.SECURITY_ALERTS)
        val timing = measure(card, AlertsTestTags.LIST) {
            runCatching { composeRule.waitUntil(WAIT_MILLIS) { networkSecuritySession.latest.value != null } }
        }
        composeRule.waitForIdle()
        val alerts = requireNotNull(SecurityAlerts.of(appScanSession.latest.value, networkSecuritySession.latest.value))

        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        val cardText = composeRule.onNodeWithTag(scrollToCard(ProductAreaId.SECURITY_ALERTS)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

        write(
            "alerts",
            timing + listOf(
                "onWifi=${alerts.onWifi} incompleteApps=${alerts.incompleteApps}",
                "center reviewRecommended=${alerts.reviewRecommended} " +
                    "forYourInformation=${alerts.forYourInformation} reviewed=${alerts.reviewed} " +
                    "dismissed=${alerts.dismissed}",
                "center apps=${alerts.alerts.count { it is Alert.AppAlert }} " +
                    "network=${alerts.alerts.count { it is Alert.NetworkAlert }}",
                "center c02.active=${alerts.count("C-02", FindingStatus.ACTIVE)} " +
                    "c02.all=${alerts.count("C-02", null)} r08=${alerts.count("R-08", null)}",
                "testApk.visible=${testApkVisible()}",
                "card ${cardCounts(cardText)}",
            ),
        )

        // The card shows the alert center's counts (UI-SCR-001 V0.7): no other numbers.
        assertEquals(expectedCard(alerts), cardCounts(cardText))
    }

    /** Step 11e: App Security's cold time from the tap to its content, measured the same way, for comparison. */
    @Test
    fun appSecurityOnThePhone() {
        assertNull("no scan before App Security opens", appScanSession.latest.value)
        val card = scrollToCard(ProductAreaId.APP_SECURITY)

        val timing = measure(card, AppSecurityTestTags.LIST)

        val scan = requireNotNull(appScanSession.latest.value)
        write(
            "appsecurity",
            timing + "apps=${scan.apps.size} findings=${scan.apps.sumOf { it.findings.size }} " +
                "incompleteApps=${scan.incompleteApps}",
        )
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
        const val SAMPLE_MILLIS = 5L
    }
}
