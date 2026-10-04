package com.teckflame.netmeter.buildlogic

import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** Java bytecode level for every module (see the V0.1 implementation plan). */
internal val NETMETER_JAVA_VERSION: JavaVersion = JavaVersion.VERSION_17

/**
 * Kotlin compiler settings shared by Android and JVM modules.
 * Configured on the compile tasks so it works with AGP's built-in Kotlin support and with kotlin("jvm").
 */
internal fun Project.configureKotlinCompilation() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(NETMETER_JAVA_VERSION.toString()))
        }
    }
}
