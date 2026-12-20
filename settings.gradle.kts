pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "STRIDE"

include(":app")

// Pure Kotlin layers
include(":domain")
include(":core:common")
include(":core:testing")
include(":core:tracking")            // GPS engine, filters, metrics

// Android infrastructure
include(":data")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")

// Features (one per screen area)
include(":feature:dashboard")          // Home
include(":feature:activityselection")  // Track
include(":feature:history")            // History
include(":feature:progress")           // Progress
include(":feature:profile")            // Profile
include(":feature:settings")           // Settings
include(":feature:tracking")           // Live workout, foreground service, summary
