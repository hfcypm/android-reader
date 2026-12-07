plugins {
    alias(libs.plugins.reader.android.feature)
}

android {
    buildFeatures {
        viewBinding = true
    }

    namespace = "com.hfcypm.reader.feature.home"

    // Keep generated ViewBinding Java on the Kotlin compilation source path.
    sourceSets.getByName("debug").java.srcDir(
        layout.buildDirectory.dir("generated/data_binding_base_class_source_out/debug/out"),
    )
}


// ViewBinding generation must finish before Kotlin reads the generated Java classes.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    if (name == "compileDebugKotlin") {
        dependsOn("dataBindingGenBaseClassesDebug")
        source(fileTree(layout.buildDirectory.dir("generated/data_binding_base_class_source_out/debug/out")) { include("**/*.java") })
        val compileTask = this
        doFirst {
            val binding = compileTask.inputs.files.files.firstOrNull { it.name == "FragmentHomeBinding.java" }
            println("BINDING_SOURCE=$binding")
            println("BINDING_CONTENT=" + binding?.readText()?.take(300))
        }
    }
}
