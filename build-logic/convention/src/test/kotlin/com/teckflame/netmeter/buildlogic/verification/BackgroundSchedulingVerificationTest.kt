package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture tests for `verifyNoBackgroundScheduling` (OD-097, NFR-BATTERY-001, TC-V09-012). Each file in
 * `background-scheduling/forbidden/` is production-style code that breaks one rule and must fail; the file in
 * `background-scheduling/allowed/` mentions every forbidden name only in comments and uses look-alike names, and must
 * pass. The manifest fixtures check NetMeter's own `<service>` and `<receiver>` declarations.
 */
class BackgroundSchedulingVerificationTest {
    private fun fixture(path: String): String =
        requireNotNull(javaClass.getResource("/background-scheduling/$path")) { "Missing fixture $path" }.readText()

    private fun violations(path: String): List<String> {
        val result = findBackgroundScheduling(path, fixture(path))
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    private fun manifestViolations(path: String): List<String> {
        val result = requireNotNull(javaClass.getResourceAsStream("/background-scheduling/$path")) { "Missing $path" }
            .use { findOwnBackgroundComponents(path, it, "com.teckflame.netmeter") }
        println("[$path] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun commentsAndLookAlikeNamesPass() {
        assertEquals(emptyList<String>(), violations("allowed/NoBackgroundWork.kt"))
    }

    @Test
    fun everyForbiddenApiFails() {
        val fixtures = mapOf(
            "androidx.work" to "AndroidxWork.kt",
            "WorkManager" to "WorkManager.kt",
            "android.app.job" to "AndroidAppJob.kt",
            "JobScheduler" to "JobScheduler.kt",
            "JobService" to "JobService.kt",
            "JobInfo" to "JobInfo.kt",
            "AlarmManager" to "AlarmManager.kt",
            "ALARM_SERVICE" to "ALARM_SERVICE.kt",
            "AlarmManagerCompat" to "AlarmManagerCompat.kt",
            "startForegroundService" to "startForegroundService.kt",
            "startForeground" to "startForeground.kt",
            "LifecycleService" to "LifecycleService.kt",
            "AbstractThreadedSyncAdapter" to "AbstractThreadedSyncAdapter.kt",
            "SyncAdapter" to "SyncAdapter.kt",
        )
        assertEquals("one fixture per forbidden name", FORBIDDEN_BACKGROUND_SCHEDULING_APIS.toSet(), fixtures.keys)
        fixtures.forEach { (api, file) ->
            val result = violations("forbidden/$file")
            assertTrue(
                "$api must be reported, got $result",
                result.any { it.endsWith("forbidden background scheduling API (OD-097): $api") },
            )
        }
    }

    @Test
    fun everyForbiddenSuperclassFails() {
        mapOf(
            "Service" to "ExtendsService.kt",
            "BroadcastReceiver" to "ExtendsBroadcastReceiver.kt",
            "LifecycleService" to "LifecycleService.kt",
        ).forEach { (superclass, file) ->
            val result = violations("forbidden/$file")
            assertTrue(
                "$superclass must be reported, got $result",
                result.any { it.endsWith("forbidden background component subclass (OD-097): $superclass") },
            )
        }
    }

    @Test
    fun javaExtendsFails() {
        assertEquals(
            listOf("forbidden/ExtendsService.java:3: forbidden background component subclass (OD-097): Service"),
            violations("forbidden/ExtendsService.java"),
        )
    }

    @Test
    fun reflectionByNameInAStringFails() {
        assertEquals(
            listOf(
                "forbidden/ReflectionString.kt:4: forbidden background scheduling API (OD-097): androidx.work",
                "forbidden/ReflectionString.kt:4: forbidden background scheduling API (OD-097): WorkManager",
            ),
            violations("forbidden/ReflectionString.kt"),
        )
    }

    @Test
    fun ownServiceAndReceiverFail() {
        assertEquals(
            listOf("manifests/OwnService.xml: NetMeter's own <service> is not allowed (OD-097, no background work): .sync.SyncService"),
            manifestViolations("manifests/OwnService.xml"),
        )
        assertEquals(
            listOf(
                "manifests/OwnReceiver.xml: NetMeter's own <receiver> is not allowed (OD-097, no background work): " +
                    "com.teckflame.netmeter.BootReceiver",
            ),
            manifestViolations("manifests/OwnReceiver.xml"),
        )
    }

    @Test
    fun libraryComponentsAndRemovedDeclarationsPass() {
        assertEquals(emptyList<String>(), manifestViolations("manifests/LibraryAndRemoved.xml"))
    }

    @Test
    fun theForbiddenListsCoverTheRequiredApis() {
        // OD-097. Removing a name from a list must fail this test, not pass silently.
        assertEquals(
            setOf(
                "androidx.work", "WorkManager", "android.app.job", "JobScheduler", "JobService", "JobInfo",
                "AlarmManager", "ALARM_SERVICE", "AlarmManagerCompat", "startForegroundService", "startForeground",
                "LifecycleService", "AbstractThreadedSyncAdapter", "SyncAdapter",
            ),
            FORBIDDEN_BACKGROUND_SCHEDULING_APIS.toSet(),
        )
        assertEquals(setOf("Service", "BroadcastReceiver", "LifecycleService"), FORBIDDEN_BACKGROUND_SUPERCLASSES.toSet())
    }

    @Test
    fun theManifestPolicyForbidsTheBackgroundPermissions() {
        // The permission part lives in the existing manifest gate (OD-097 option A): the policy file must keep these.
        val forbidden = policyLines(java.io.File("../../config/manifest/forbidden-permissions.txt").readText()).toSet()
        listOf(
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.SCHEDULE_EXACT_ALARM",
            "android.permission.USE_EXACT_ALARM",
        ).forEach { assertTrue("$it must stay forbidden", it in forbidden) }
        val denylist = policyLines(java.io.File("../../config/dependencies/denylist.txt").readText())
        assertTrue("androidx.work must stay denylisted", "androidx.work:*" in denylist)
    }
}
