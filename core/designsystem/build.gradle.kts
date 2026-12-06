plugins {
    alias(libs.plugins.reader.android.library.viewbinding)
}

android {
    namespace = "com.hfcypm.reader.core.designsystem"
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.google.material)
    testImplementation(libs.robolectric)
}
