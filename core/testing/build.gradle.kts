plugins {
    alias(libs.plugins.stride.jvm.library)
}

// Test doubles shared by unit tests of :domain and the feature modules.
dependencies {
    api(project(":domain"))
    api(libs.junit4)
    api(libs.kotlinx.coroutines.test)
}
