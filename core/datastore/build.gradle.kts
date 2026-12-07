plugins {
    alias(libs.plugins.reader.android.library)
    alias(libs.plugins.reader.hilt)
}

android {
    namespace = "com.hfcypm.reader.core.datastore"
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
