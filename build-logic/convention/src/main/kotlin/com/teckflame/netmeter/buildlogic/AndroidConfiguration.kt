package com.teckflame.netmeter.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Project

/** SDK levels and Java level for the application module (ADR-0004). */
internal fun Project.configureAndroidApplication(extension: ApplicationExtension) {
    extension.apply {
        compileSdk = libs.intVersion("compileSdk")
        defaultConfig {
            minSdk = libs.intVersion("minSdk")
            targetSdk = libs.intVersion("targetSdk")
        }
        compileOptions {
            sourceCompatibility = NETMETER_JAVA_VERSION
            targetCompatibility = NETMETER_JAVA_VERSION
        }
        lint { configureLintAsErrors() }
    }
    configureKotlinCompilation()
    configureDetekt()
}

/** SDK levels and Java level for Android library modules (ADR-0004). */
internal fun Project.configureAndroidLibrary(extension: LibraryExtension) {
    extension.apply {
        compileSdk = libs.intVersion("compileSdk")
        defaultConfig {
            minSdk = libs.intVersion("minSdk")
        }
        lint {
            targetSdk = libs.intVersion("targetSdk")
            configureLintAsErrors()
        }
        testOptions {
            targetSdk = libs.intVersion("targetSdk")
        }
        compileOptions {
            sourceCompatibility = NETMETER_JAVA_VERSION
            targetCompatibility = NETMETER_JAVA_VERSION
        }
    }
    configureKotlinCompilation()
    configureDetekt()
    configureAndroidCoverage(extension)
}
