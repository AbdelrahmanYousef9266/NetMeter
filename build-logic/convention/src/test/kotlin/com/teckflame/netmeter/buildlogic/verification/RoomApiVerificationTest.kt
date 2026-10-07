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

    private fun destructive(path: String): List<String> {
        val source = requireNotNull(javaClass.getResource("/room-api/$path")) { "Missing fixture $path" }.readText()
        val result = findDestructiveMigrations(path, source)
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    /** PRIV-CTRL-013, TC-V04-008: every destructive fallback variant fails, with the variant named. */
    @Test
    fun everyDestructiveMigrationVariantFails() {
        assertEquals(
            listOf(
                "destructive/FallbackToDestructiveMigration.kt:4: forbidden destructive migration (PRIV-CTRL-013): " +
                    "fallbackToDestructiveMigration",
            ),
            destructive("destructive/FallbackToDestructiveMigration.kt"),
        )
        assertEquals(
            listOf(
                "destructive/OnDowngrade.kt:4: forbidden destructive migration (PRIV-CTRL-013): " +
                    "fallbackToDestructiveMigrationOnDowngrade",
            ),
            destructive("destructive/OnDowngrade.kt"),
        )
        assertEquals(
            listOf(
                "destructive/From.kt:4: forbidden destructive migration (PRIV-CTRL-013): " +
                    "fallbackToDestructiveMigrationFrom",
            ),
            destructive("destructive/From.kt"),
        )
    }

    @Test
    fun destructiveMigrationByReflectionFails() {
        assertEquals(
            listOf(
                "destructive/Reflection.java:6: forbidden destructive migration (PRIV-CTRL-013): " +
                    "fallbackToDestructiveMigration",
            ),
            destructive("destructive/Reflection.java"),
        )
    }

    /** A future variant with the same prefix is caught too. */
    @Test
    fun anyNameWithTheDestructivePrefixFails() {
        val result = findDestructiveMigrations("Future.kt", "val b = builder.fallbackToDestructiveMigrationEverywhere()")
        assertEquals(listOf("Future.kt:1: forbidden destructive migration (PRIV-CTRL-013): " +
            "fallbackToDestructiveMigrationEverywhere"), result)
    }

    @Test
    fun migrationsAndCommentsPassTheDestructiveCheck() {
        assertEquals(emptyList<String>(), destructive("allowed/MigrationsOnly.kt"))
    }

    @Test
    fun knownDestructiveVariantsAreListed() {
        assertEquals(
            setOf(
                "fallbackToDestructiveMigration",
                "fallbackToDestructiveMigrationOnDowngrade",
                "fallbackToDestructiveMigrationFrom",
            ),
            KNOWN_DESTRUCTIVE_MIGRATION_APIS.toSet(),
        )
        KNOWN_DESTRUCTIVE_MIGRATION_APIS.forEach { name ->
            assertEquals(1, findDestructiveMigrations("X.kt", "builder.$name()").size)
        }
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
