plugins {
    alias(libs.plugins.stride.android.feature)
}

android {
    namespace = "com.stride.fitness.feature.activityselection"
}

dependencies {
    // Read-only view of the tracking session (to offer "return to workout").
    implementation(project(":core:tracking"))
}
