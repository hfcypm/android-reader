plugins {
    alias(libs.plugins.reader.jvm.library)
}

dependencies {
    api(projects.core.common)
    api(projects.core.model)
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.coroutines.core)
}
