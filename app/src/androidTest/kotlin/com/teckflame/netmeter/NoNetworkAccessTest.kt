package com.teckflame.netmeter

import android.Manifest
import android.content.pm.PackageManager
import android.system.ErrnoException
import android.system.OsConstants
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * TC-V01-013 (NFR-PRIVACY-003, ADR-0006): NetMeter cannot open a network socket.
 *
 * The test runs in NetMeter's own process and UID. Without the INTERNET permission, Android refuses to
 * create an IP socket at all, before any packet is sent. Depending on the Android version this is reported
 * as EACCES or EPERM (Android 16 on a Galaxy S22 Ultra reports "socket failed: EPERM"). Only those two
 * permission errors pass. A successful connect, a timeout, ENETUNREACH, EHOSTUNREACH, ECONNREFUSED, or any
 * other error fails the test: those are inconclusive or mean the network was reachable.
 *
 * Target: 192.0.2.1:443 (RFC 5737 TEST-NET-1, never routed), so even a wrong result contacts no real host.
 */
@HiltAndroidTest
class NoNetworkAccessTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun internetPermissionIsNeitherRequestedNorGranted() {
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))

        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()
        assertFalse(
            "INTERNET must not be requested, found: ${requested.toList()}",
            Manifest.permission.INTERNET in requested,
        )
    }

    @Test
    fun socketConnectIsBlockedByMissingPermission() {
        val error = try {
            Socket().use { it.connect(InetSocketAddress(TEST_NET_1_ADDRESS, HTTPS_PORT), CONNECT_TIMEOUT_MILLIS) }
            fail("Socket connect to $TEST_NET_1_ADDRESS:$HTTPS_PORT succeeded; NetMeter must not open sockets")
            return
        } catch (e: IOException) {
            e
        }

        val chain = generateSequence<Throwable>(error) { it.cause }.toList()
        val describedChain = chain.joinToString(" <- ") { "${it::class.java.simpleName}: ${it.message}" }
        val errno = errnoName(chain)
        println("TC-V01-013: socket blocked with ${errno ?: "no errno"}; $describedChain")

        assertTrue(
            "Expected EACCES or EPERM (blocked by missing INTERNET permission); got ${errno ?: "no errno"}. " +
                "Timeouts and network errors are not a pass. Actual: $describedChain",
            errno in PERMISSION_ERRNOS,
        )
    }

    /**
     * The errno name of the failure. Taken from an [ErrnoException] in the cause chain if there is one;
     * otherwise parsed from the exception message (for example "socket failed: EPERM (Operation not
     * permitted)"), because on Android 16 the SocketException carries the errno only in its message.
     */
    private fun errnoName(chain: List<Throwable>): String? =
        chain.filterIsInstance<ErrnoException>().firstOrNull()?.let { OsConstants.errnoName(it.errno) }
            ?: chain.firstNotNullOfOrNull { ERRNO_IN_MESSAGE.find(it.message.orEmpty())?.groupValues?.get(1) }

    private companion object {
        /** RFC 5737 TEST-NET-1: documentation range, never routed on the internet. */
        const val TEST_NET_1_ADDRESS = "192.0.2.1"
        const val HTTPS_PORT = 443
        const val CONNECT_TIMEOUT_MILLIS = 2_000

        /** The only outcomes that prove the socket was refused for lack of the INTERNET permission. */
        val PERMISSION_ERRNOS = setOf("EACCES", "EPERM")

        /** An errno name such as EPERM or ENETUNREACH inside an exception message. */
        val ERRNO_IN_MESSAGE = Regex("""\b(E[A-Z]{2,})\b""")
    }
}
