plugins {
    alias(libs.plugins.reader.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(projects.core.common)
    implementation(libs.kotlinx.serialization.json)
}
