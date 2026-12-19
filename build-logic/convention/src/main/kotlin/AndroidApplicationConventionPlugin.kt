import com.android.build.api.dsl.ApplicationExtension
import com.stride.buildlogic.StrideBuildConfig
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")

            extensions.configure<ApplicationExtension> {
                compileSdk = StrideBuildConfig.COMPILE_SDK
                compileSdkMinor = StrideBuildConfig.COMPILE_SDK_MINOR
                defaultConfig {
                    minSdk = StrideBuildConfig.MIN_SDK
                    targetSdk = StrideBuildConfig.TARGET_SDK
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                compileOptions {
                    sourceCompatibility = StrideBuildConfig.JAVA_VERSION
                    targetCompatibility = StrideBuildConfig.JAVA_VERSION
                }
            }
        }
    }
}
