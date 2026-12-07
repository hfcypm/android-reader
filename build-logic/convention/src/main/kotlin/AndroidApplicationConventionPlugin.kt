import com.android.build.api.dsl.ApplicationExtension
import com.hfcypm.reader.buildlogic.AndroidBuildConfig
import com.hfcypm.reader.buildlogic.configureKotlinAndroid
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "com.android.application")
            apply(plugin = "org.jetbrains.kotlin.android")

            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = AndroidBuildConfig.TARGET_SDK
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                buildFeatures {
                    viewBinding = true
                    buildConfig = true
                }
                testOptions {
                    animationsDisabled = true
                    unitTests {
                        isIncludeAndroidResources = true
                        isReturnDefaultValues = true
                    }
                }
            }

            tasks.withType(KotlinCompile::class.java).configureEach {
                val variant = name.removePrefix("compile").removeSuffix("Kotlin")
                if (variant.isEmpty() || variant.contains("Test")) return@configureEach
                dependsOn("dataBindingGenBaseClasses$variant")
                include("**/*.java")
                source(fileTree(layout.buildDirectory.dir("generated/data_binding_base_class_source_out/$variant/out")))
            }
        }
    }
}
