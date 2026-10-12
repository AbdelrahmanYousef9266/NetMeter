package com.teckflame.netmeter.core.data.networksecurity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teckflame.netmeter.core.data.source.networksecurity.AndroidNetworkSecurityPlatform
import com.teckflame.netmeter.core.data.source.networksecurity.DefaultNetworkSecuritySource
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityTransport
import com.teckflame.netmeter.core.testing.rules.TestFindingRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * TC-V06-005 (FR-NETSEC-001, -002; V0.6 step 6): the real Network Security source on a device, through the real
 * callbacks. Writes enums, booleans, and counts only (to logcat tag [TAG] and to `files/<test>.txt` of this test APK,
 * pulled with `run-as` for the phone check): never an SSID, BSSID, address, DNS host name, or proxy host.
 *
 * - [readsTheConnectedNetwork]: on any device; on Wi-Fi, the security type follows the API level (API 29–30 not
 *   available, OD-057; API 31+ a real type).
 * - [proxySetIsReportedWithoutItsHost]: NS-04 with a global proxy set by `settings put global http_proxy`. **Emulator
 *   only** and only with `runEmulatorOnlyTests=true` (scheduled and manual CI runs, like TC-V03-013); the proxy is
 *   always cleared afterwards, because a leftover proxy breaks the emulator's network. Never runs on a phone.
 * - [callbacksAreUnregisteredWhenCollectionStops]: this process's network requests in `dumpsys connectivity` return to
 *   the baseline after the collection is cancelled (read-only; on any device). The baseline is taken once the count has
 *   settled (V0.7 step 10d), so a request an earlier test class is still releasing is not counted.
 */
@RunWith(AndroidJUnit4::class)
class NetworkSecuritySourceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun newSource() =
        DefaultNetworkSecuritySource(AndroidNetworkSecurityPlatform(context), Dispatchers.IO, scope)

    @After
    fun tearDown() {
        // V0.7 step 10d: wait until the sources' callbacks are unregistered before the next test runs.
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test
    fun readsTheConnectedNetwork() {
        val snapshot = runBlocking { withTimeout(TIMEOUT_MILLIS) { newSource().snapshots().first() } }
        val findings = TestFindingRules.network.evaluate(snapshot, Instant.now()).map { it.ruleId }
        report("readsTheConnectedNetwork", describe(snapshot) + "findings=${findings.ifEmpty { listOf("none") }}")

        assertFalse("a network that asks to sign in is not validated", snapshot.validated && snapshot.captivePortal)
        assumeTrue("Needs Wi-Fi for the security type: $snapshot", snapshot.transport == NetworkSecurityTransport.WIFI)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            assertEquals(Fact.Unavailable(UnavailableReason.RequiresAndroidApi(31)), snapshot.securityType)
        } else {
            assertTrue("API 31+ reports a real type: ${snapshot.securityType}", snapshot.securityType is Fact.Known)
        }
    }

    @Test
    fun proxySetIsReportedWithoutItsHost() {
        val requested = InstrumentationRegistry.getArguments().getString(RUN_ARGUMENT) == "true"
        assumeTrue("Runs only with the instrumentation argument $RUN_ARGUMENT=true", requested)
        assumeTrue("Never runs on a physical device (it sets a proxy)", isEmulator())
        assumeTrue("Needs Wi-Fi as the default network", defaultNetworkIsWifi())

        try {
            shell("settings put global http_proxy $TEST_PROXY")
            val snapshot = runBlocking { withTimeout(TIMEOUT_MILLIS) { newSource().snapshots().first() } }
            val findings = TestFindingRules.network.evaluate(snapshot, Instant.now())
            report("proxySetIsReportedWithoutItsHost", describe(snapshot) + "findings=${findings.map { it.ruleId }}")

            assertTrue("proxy set: $snapshot", snapshot.proxySet)
            assertTrue(findings.any { it.ruleId == "NS-04" })
            val text = snapshot.toString() + findings.joinToString()
            assertFalse("the proxy host never leaves the data layer", TEST_PROXY_HOST in text)
        } finally {
            clearProxy()
        }
    }

    @Test
    fun callbacksAreUnregisteredWhenCollectionStops() {
        // V0.7 step 10d: the baseline is taken once earlier requests of this process have settled (an earlier test
        // class may still be releasing one); the test then measures the change from it.
        val baseline = runBlocking { settledRequests() }
        val during = runBlocking {
            val collection = launch(Dispatchers.Default) { newSource().snapshots().collect {} }
            val count = awaitRequests("while collected") { it >= baseline + CALLBACKS_PER_SOURCE }
            collection.cancel()
            count
        }
        val after = runBlocking { awaitRequests("after cancel") { it == baseline } }
        report(
            "callbacksAreUnregisteredWhenCollectionStops",
            listOf("requests.baseline=$baseline", "requests.whileCollected=$during", "requests.afterCancel=$after"),
        )
        assertEquals(baseline + CALLBACKS_PER_SOURCE, during)
        assertEquals("no callback left registered", baseline, after)
    }

    // ---------------------------------------------------------------- helpers

    private fun describe(snapshot: NetworkSecuritySnapshot): List<String> {
        val fact = snapshot.securityType
        val type = when {
            fact is Fact.Known -> fact.value.name
            fact is Fact.Unavailable && fact.reason is UnavailableReason.RequiresAndroidApi -> "NOT_AVAILABLE"
            else -> "UNKNOWN"
        }
        return listOf(
            "api=${Build.VERSION.SDK_INT}",
            "transport=${snapshot.transport}",
            "securityType=$type",
            "validated=${snapshot.validated}",
            "captivePortal=${snapshot.captivePortal}",
            "privateDns=${snapshot.privateDns}",
            "proxySet=${snapshot.proxySet}",
        )
    }

    private fun report(name: String, lines: List<String>) {
        lines.forEach { Log.i(TAG, "$name $it") }
        File(context.filesDir, "$name.txt").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    /**
     * This process's request count once it has not changed for [SETTLED_POLLS] polls in a row (a request an earlier
     * test is still releasing has gone), or fails after [POLLS] polls: a bounded wait, not a retry of the assertion.
     */
    private suspend fun settledRequests(): Int {
        var last = ownNetworkRequests()
        var stable = 0
        repeat(POLLS) {
            delay(POLL_MILLIS)
            val now = ownNetworkRequests()
            stable = if (now == last) stable + 1 else 0
            last = now
            if (stable >= SETTLED_POLLS) return now
        }
        throw AssertionError("baseline: this process's network requests did not settle (last $last)")
    }

    /** Polls `dumpsys connectivity` until [done] holds for this process's request count, or fails after a while. */
    private suspend fun awaitRequests(step: String, done: (Int) -> Boolean): Int {
        var count = ownNetworkRequests()
        repeat(POLLS) {
            if (done(count)) return count
            delay(POLL_MILLIS)
            count = ownNetworkRequests()
        }
        throw AssertionError("$step: this process has $count network requests")
    }

    /**
     * Network requests of this process in the "Network Requests:" section of `dumpsys connectivity` (the request log
     * further down repeats old requests, so it is not counted). Owners appear as `uid/pid:<uid>/<pid>` on current
     * Android and `uid/<uid> pid/<pid>` on older releases.
     */
    private fun ownNetworkRequests(): Int {
        val lines = shell("dumpsys connectivity").lines()
        val start = lines.indexOfFirst { it.trim() == "Network Requests:" }
        check(start >= 0) { "dumpsys connectivity has no 'Network Requests:' section" }
        val indent = lines[start].indentation()
        val section = lines.drop(start + 1).takeWhile { it.isBlank() || it.indentation() > indent }
        val owner = Regex("uid/(?:pid:)?${Process.myUid()}\\b")
        return section.count { owner.containsMatchIn(it) }
    }

    private fun String.indentation() = indexOfFirst { !it.isWhitespace() }.let { if (it < 0) length else it }

    private fun defaultNetworkIsWifi(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        return connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    /** Clears the global proxy and checks that Android no longer reports one. */
    private fun clearProxy() {
        shell("settings put global http_proxy :0")
        shell("settings delete global http_proxy")
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        repeat(POLLS) {
            if (connectivity.defaultProxy == null) return
            Thread.sleep(POLL_MILLIS)
        }
        throw AssertionError("The global proxy is still set after clearing it")
    }

    private fun shell(command: String): String {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

    /** Emulator system images report the goldfish or ranchu virtual hardware (as NetworkTransitionTest). */
    private fun isEmulator(): Boolean = Build.HARDWARE in setOf("ranchu", "goldfish")

    private companion object {
        const val TAG = "NetMeterNetSec"
        const val RUN_ARGUMENT = "runEmulatorOnlyTests"
        const val TIMEOUT_MILLIS = 15_000L
        const val POLLS = 20
        const val POLL_MILLIS = 250L

        /** Unchanged polls that count as settled for the baseline (0.75 s). */
        const val SETTLED_POLLS = 3

        /** The default-network callback and the Wi-Fi-transport callback. */
        const val CALLBACKS_PER_SOURCE = 2

        /** TEST-NET-1 (RFC 5737), never routed: nothing is ever sent to it. */
        const val TEST_PROXY_HOST = "192.0.2.1"
        const val TEST_PROXY = "$TEST_PROXY_HOST:3128"
    }
}
