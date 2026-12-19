plugins {
    alias(libs.plugins.stride.android.library)
    alias(libs.plugins.stride.android.compose)
}

android {
    namespace = "com.stride.fitness.core.designsystem"
}

dependencies {
    // Domain models only (ActivityType → icon/label); no use cases are referenced here.
    api(project(":domain"))
    implementation(project(":core:common"))
}
