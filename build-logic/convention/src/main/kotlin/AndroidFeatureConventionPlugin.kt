import com.android.build.api.dsl.LibraryExtension
import com.teckflame.netmeter.buildlogic.configureViewModelCoverage
import com.teckflame.netmeter.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `netmeter.android.feature`: `:feature:*` modules.
 *
 * Android library + Compose + Hilt (KSP) + type-safe navigation routes (kotlinx-serialization).
 * Features depend on `:core:domain` and `:core:designsystem` only. They must not depend on
 * `:core:data` or on other features (Component Architecture, dependency rules).
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("netmeter.android.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            pluginManager.apply("com.google.devtools.ksp")

            extensions.configure<LibraryExtension> {
                buildFeatures {
                    compose = true
                }
                // V0.95 step 7 (TC-V095-009): the shared screenshot rule, test sources only (no module, no
                // dependency); each feature module's screenshot class uses it with its own fixtures.
                sourceSets.getByName("androidTest").kotlin.directories +=
                    rootDir.resolve("core/testing/src/androidTestScreenshot/kotlin").path
            }
            configureViewModelCoverage()

            dependencies {
                add("implementation", project(":core:domain"))
                add("implementation", project(":core:designsystem"))

                add("implementation", libs.findLibrary("androidx.lifecycle.runtime.compose").get())
                add("implementation", libs.findLibrary("androidx.lifecycle.viewmodel.compose").get())
                add("implementation", libs.findLibrary("androidx.navigation.compose").get())
                add("implementation", libs.findLibrary("androidx.hilt.lifecycle.viewmodel.compose").get())
                add("implementation", libs.findLibrary("hilt.android").get())
                add("ksp", libs.findLibrary("hilt.compiler").get())

                add("implementation", libs.findLibrary("androidx.compose.ui.tooling.preview").get())
                add("debugImplementation", libs.findLibrary("androidx.compose.ui.tooling").get())

                add("testImplementation", project(":core:testing"))
                add("testImplementation", libs.findLibrary("turbine").get())

                add("androidTestImplementation", platform(libs.findLibrary("androidx.compose.bom").get()))
                add("androidTestImplementation", libs.findLibrary("androidx.compose.ui.test.junit4").get())
                add("androidTestImplementation", libs.findLibrary("androidx.test.ext.junit").get())
                add("androidTestImplementation", libs.findLibrary("androidx.test.runner").get())
                add("debugImplementation", libs.findLibrary("androidx.compose.ui.test.manifest").get())
            }
        }
    }
}
