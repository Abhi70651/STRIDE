plugins {
    alias(libs.plugins.stride.android.feature)
}

android {
    namespace = "com.stride.fitness.feature.tracking"
}

dependencies {
    api(project(":core:tracking"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
