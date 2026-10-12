import com.teckflame.netmeter.buildlogic.NETMETER_JAVA_VERSION
import com.teckflame.netmeter.buildlogic.configureDetekt
import com.teckflame.netmeter.buildlogic.configureJvmCoverage
import com.teckflame.netmeter.buildlogic.configureKotlinCompilation
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/**
 * `netmeter.jvm.library`: pure Kotlin/JVM modules (`:core:domain`, `:core:detection`, `:core:testing`).
 * No Android plugin, so Android APIs cannot be used (NFR-MAINT-003).
 */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")

            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = NETMETER_JAVA_VERSION
                targetCompatibility = NETMETER_JAVA_VERSION
            }
            configureKotlinCompilation()
            configureDetekt()
            configureJvmCoverage()
        }
    }
}
