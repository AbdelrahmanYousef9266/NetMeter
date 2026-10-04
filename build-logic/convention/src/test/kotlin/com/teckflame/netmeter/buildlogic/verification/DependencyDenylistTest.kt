package com.teckflame.netmeter.buildlogic.verification

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Fixture tests for the dependency denylist check (TC-V01-015), using the real `config/dependencies/denylist.txt`. */
class DependencyDenylistTest {
    private val patterns = policyLines(File("../../config/dependencies/denylist.txt").readText())

    private val cleanClasspath = listOf(
        "androidx.compose.ui:ui-android:1.12.1",
        "com.google.dagger:hilt-android:2.60.1",
        "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0",
        "com.google.guava:listenablefuture:1.0",
    )

    private fun denied(classpath: List<String>): List<String> =
        findDeniedDependencies(classpath, patterns).also { println("denied=$it") }

    @Test
    fun cleanClasspathPasses() {
        assertEquals(emptyList<String>(), denied(cleanClasspath))
    }

    @Test
    fun transitiveHttpClientAndTelemetryFail() {
        val polluted = cleanClasspath + listOf(
            "com.squareup.okhttp3:okhttp:4.12.0",
            "com.google.firebase:firebase-analytics:22.0.0",
            "com.google.android.gms:play-services-base:18.5.0",
            "io.sentry:sentry-android:7.0.0",
        )
        assertEquals(
            listOf(
                "com.google.android.gms:play-services-base:18.5.0",
                "com.google.firebase:firebase-analytics:22.0.0",
                "com.squareup.okhttp3:okhttp:4.12.0",
                "io.sentry:sentry-android:7.0.0",
            ),
            denied(polluted),
        )
    }

    @Test
    fun globMatchesModulePrefix() {
        assertEquals(listOf("io.ktor:ktor-client-core:3.0.0"), denied(listOf("io.ktor:ktor-client-core:3.0.0", "io.ktor:ktor-utils:3.0.0")))
    }
}
