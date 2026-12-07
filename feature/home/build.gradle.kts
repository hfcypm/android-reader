plugins {
    alias(libs.plugins.reader.android.feature)
}

android {
    buildFeatures {
        viewBinding = true
    }

    namespace = "com.hfcypm.reader.feature.home"
}
