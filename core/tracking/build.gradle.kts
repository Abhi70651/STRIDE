plugins {
    alias(libs.plugins.stride.jvm.library)
}

// GPS tracking engine: pure Kotlin so every calculation and state transition is unit-tested on
// the JVM. Android pieces (LocationManager, foreground service) live in :feature:tracking.
dependencies {
    api(project(":domain"))
    api(libs.kotlinx.coroutines.core)
    api(libs.javax.inject)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
