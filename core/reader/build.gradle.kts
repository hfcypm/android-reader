plugins {
    alias(libs.plugins.reader.android.library)
    alias(libs.plugins.reader.hilt)
}

android {
    namespace = "com.hfcypm.reader.core.reader"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.network)
    implementation(libs.jsoup)
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
}
