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
    constrainAndroidTestLibraries()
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
    constrainAndroidTestLibraries()
}

/**
 * V0.95 step 3: the minimum Espresso for API 37, as a dependency **constraint** on `androidTestImplementation` only.
 * A constraint adds nothing to a module that doesn't already use Espresso (it arrives through Compose ui-test); where
 * it is used, 3.5.0 resolves to the catalog's version (3.7.0: `getSystemService` instead of the reflective
 * `InputManager.getInstance`, which API 37 removed). Test classpaths only, never the release runtime classpath.
 */
private fun Project.constrainAndroidTestLibraries() {
    val espresso = libs.findLibrary("androidx.test.espresso.core").get().get()
    dependencies.constraints.add(
        "androidTestImplementation",
        "${espresso.module}:${espresso.versionConstraint.requiredVersion}",
    ) {
        because("API 37 removed InputManager.getInstance, which Espresso before 3.7.0 calls by reflection")
    }
}
