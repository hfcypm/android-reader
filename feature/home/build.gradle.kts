plugins {
    alias(libs.plugins.reader.android.feature)
}

android {
    buildFeatures {
        viewBinding = true
    }

    namespace = "com.hfcypm.reader.feature.home"
}

// Temporary CI diagnostic; removed once the binding generation pipeline is verified.
val diagnosticBuildDir = layout.buildDirectory.get().asFile
val diagnosticViewBinding = (extensions.getByName("android") as com.android.build.api.dsl.LibraryExtension).buildFeatures.viewBinding
tasks.register("diagnoseViewBinding") {
    dependsOn("dataBindingGenBaseClassesDebug")
    doLast {
        println("VIEW_BINDING_ENABLED=$diagnosticViewBinding")
        println("VIEW_BINDING_FILES=" + diagnosticBuildDir.walkTopDown().filter { it.name.contains("Binding") }.joinToString { it.path })
    }
}
