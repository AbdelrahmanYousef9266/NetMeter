import com.android.build.api.dsl.ApplicationExtension
import com.teckflame.netmeter.buildlogic.configureAndroidApplication
import com.teckflame.netmeter.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `netmeter.android.application`: the `:app` module.
 * Android application + Hilt (KSP). Compose is added in build-order step 9.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")

            extensions.configure<ApplicationExtension> {
                configureAndroidApplication(this)
            }

            dependencies {
                add("implementation", libs.findLibrary("hilt.android").get())
                add("ksp", libs.findLibrary("hilt.compiler").get())
            }
        }
    }
}
