package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Fixture tests for the Room multi-instance invalidation source check (SEC-CTRL-018, TC-V04-022). Files in
 * `room-api/forbidden/` call a forbidden builder method and must fail; the file in `room-api/allowed/` names them
 * only in comments and must pass.
 */
class RoomApiVerificationTest {
    private fun violations(path: String): List<String> {
        val source = requireNotNull(javaClass.getResource("/room-api/$path")) { "Missing fixture $path" }.readText()
        val result = findForbiddenRoomApis(path, source)
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun enableMultiInstanceInvalidationFails() {
        assertEquals(
            listOf(
                "forbidden/EnableMultiInstanceInvalidation.kt:4: forbidden Room multi-instance invalidation API " +
                    "(SEC-CTRL-018): enableMultiInstanceInvalidation",
            ),
            violations("forbidden/EnableMultiInstanceInvalidation.kt"),
        )
    }

    @Test
    fun setMultiInstanceInvalidationServiceIntentFails() {
        assertEquals(
            listOf(
                "forbidden/SetMultiInstanceInvalidationServiceIntent.kt:4: forbidden Room multi-instance invalidation " +
                    "API (SEC-CTRL-018): setMultiInstanceInvalidationServiceIntent",
            ),
            violations("forbidden/SetMultiInstanceInvalidationServiceIntent.kt"),
        )
    }

    @Test
    fun commentsMayNameTheMethods() {
        assertEquals(emptyList<String>(), violations("allowed/SingleProcessDatabase.kt"))
    }

    @Test
    fun theForbiddenListCoversBothBuilderMethods() {
        // Removing a name from the list must fail this test, not pass silently.
        assertEquals(
            setOf("enableMultiInstanceInvalidation", "setMultiInstanceInvalidationServiceIntent"),
            FORBIDDEN_ROOM_APIS.toSet(),
        )
    }
}
