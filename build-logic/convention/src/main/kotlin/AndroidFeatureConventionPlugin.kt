import com.hfcypm.reader.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Feature modules share UI/DI defaults, but may only consume domain contracts.
 * They cannot depend on :core:data, :core:database, :core:network or another feature.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "reader.android.library.viewbinding")
            apply(plugin = "reader.hilt")
            apply(plugin = "org.jetbrains.kotlin.plugin.parcelize")
            configureViewBindingJavaSources()

            dependencies {
                add("implementation", project(":core:common"))
                add("implementation", project(":core:model"))
                add("implementation", project(":core:domain"))
                add("implementation", project(":core:designsystem"))
                add("implementation", project(":core:ui"))
                add("implementation", libs.findLibrary("androidx.core.ktx").get())
                add("implementation", libs.findLibrary("androidx.appcompat").get())
                add("implementation", libs.findLibrary("androidx.activity.ktx").get())
                add("implementation", libs.findLibrary("androidx.fragment.ktx").get())
                add("implementation", libs.findLibrary("androidx.lifecycle.runtime.ktx").get())
                add("implementation", libs.findLibrary("androidx.lifecycle.viewmodel.ktx").get())
                add("implementation", libs.findLibrary("androidx.lifecycle.viewmodel.savedstate").get())
                add("implementation", libs.findLibrary("androidx.recyclerview").get())
                add("implementation", libs.findLibrary("androidx.swiperefreshlayout").get())
                add("implementation", libs.findLibrary("androidx.constraintlayout").get())
                add("implementation", libs.findLibrary("google.material").get())
                add("implementation", libs.findLibrary("kotlinx.coroutines.android").get())
                add("testImplementation", project(":core:testing"))
                add("testImplementation", libs.findLibrary("turbine").get())
            }
        }
    }
}

/**
 * KSP does not automatically treat AGP's generated ViewBinding Java as Kotlin
 * compilation input. Register it explicitly so Hilt/KSP and Kotlin see the
 * same binding classes, with the correct generation-task dependency.
 */
private fun Project.configureViewBindingJavaSources() {
    tasks.withType(KotlinCompile::class.java).configureEach {
        val variant = name.removePrefix("compile").removeSuffix("Kotlin")
        if (variant.isEmpty() || variant.contains("Test")) return@configureEach
        dependsOn("dataBindingGenBaseClasses$variant")
        javaSources.from(
            fileTree(layout.buildDirectory.dir("generated/data_binding_base_class_source_out/$variant/out")),
        )
    }
}
