import com.android.build.api.dsl.LibraryExtension
import com.stride.buildlogic.StrideBuildConfig
import com.stride.buildlogic.lib
import com.stride.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                compileSdk = StrideBuildConfig.COMPILE_SDK
                compileSdkMinor = StrideBuildConfig.COMPILE_SDK_MINOR
                defaultConfig {
                    minSdk = StrideBuildConfig.MIN_SDK
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                compileOptions {
                    sourceCompatibility = StrideBuildConfig.JAVA_VERSION
                    targetCompatibility = StrideBuildConfig.JAVA_VERSION
                }
            }

            dependencies {
                add("testImplementation", libs.lib("junit4"))
            }
        }
    }
}
