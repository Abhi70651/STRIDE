plugins {
    alias(libs.plugins.stride.android.library)
    alias(libs.plugins.stride.android.hilt)
}

android {
    namespace = "com.stride.fitness.core.datastore"
}

dependencies {
    implementation(project(":core:common"))
    api(libs.androidx.datastore.preferences)
}
