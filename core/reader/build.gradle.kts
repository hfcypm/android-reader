plugins {
    alias(libs.plugins.reader.android.library)
    alias(libs.plugins.reader.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.hfcypm.reader.core.reader"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.network)
    implementation(libs.jsoup)
    implementation(libs.okhttp)
    implementation(libs.pdfbox.android)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
}
