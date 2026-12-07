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
tasks.register("diagnoseViewBinding") {
    doLast {
        val android = extensions.getByName("android") as com.android.build.api.dsl.LibraryExtension
        println("VIEW_BINDING_ENABLED=${android.buildFeatures.viewBinding}")
        println("VIEW_BINDING_FILES=" + fileTree("build") { include("**/*Binding*") }.files.joinToString())
    }
}
