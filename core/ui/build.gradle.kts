plugins {
    alias(libs.plugins.reader.android.library.viewbinding)
}

android {
    namespace = "com.hfcypm.reader.core.ui"
}

dependencies {
    api(projects.core.designsystem)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.google.material)
}
