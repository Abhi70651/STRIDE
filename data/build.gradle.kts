plugins {
    alias(libs.plugins.stride.android.library)
    alias(libs.plugins.stride.android.hilt)
}

android {
    namespace = "com.stride.fitness.data"
}

dependencies {
    api(project(":domain"))
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlinx.coroutines.test)
}
