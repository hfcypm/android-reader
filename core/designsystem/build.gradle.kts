plugins {
    alias(libs.plugins.reader.android.library.viewbinding)
}

android {
    namespace = "com.hfcypm.reader.core.designsystem"
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.core.ktx)
    api(libs.androidx.dynamicanimation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.google.material)
    testImplementation(libs.robolectric)
}
