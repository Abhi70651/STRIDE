plugins {
    alias(libs.plugins.stride.jvm.library)
}

dependencies {
    api(project(":core:common"))

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
