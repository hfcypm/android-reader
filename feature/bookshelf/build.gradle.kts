plugins {
    alias(libs.plugins.reader.android.feature)
}

android {
    namespace = "com.hfcypm.reader.feature.bookshelf"
}


dependencies {
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
