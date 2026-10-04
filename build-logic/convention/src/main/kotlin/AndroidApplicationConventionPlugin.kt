import com.android.build.api.dsl.ApplicationExtension
import com.teckflame.netmeter.buildlogic.configureAndroidApplication
import com.teckflame.netmeter.buildlogic.libs
import com.teckflame.netmeter.buildlogic.verification.registerAppVerificationTasks
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `netmeter.android.application`: the `:app` module.
 * Android application + Compose + Hilt (KSP, Hilt Gradle plugin) + privacy/security verification tasks.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")

            extensions.configure<ApplicationExtension> {
                configureAndroidApplication(this)
                buildFeatures {
                    compose = true
                }
            }

            dependencies {
                add("implementation", libs.findLibrary("hilt.android").get())
                add("ksp", libs.findLibrary("hilt.compiler").get())
            }

            // Merged-manifest and dependency-denylist checks, wired into `check` (step 11).
            registerAppVerificationTasks()
        }
    }
}
