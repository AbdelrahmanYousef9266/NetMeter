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
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "NetMeter"

include(":app")
include(":core:domain")
include(":core:detection")
include(":core:data")
include(":core:database")
include(":core:designsystem")
include(":core:findingui")
include(":core:testing")
include(":feature:dashboard")
include(":feature:appsecurity")
include(":feature:networksecurity")
include(":feature:alerts")
include(":feature:privacy")
include(":feature:network")
include(":feature:traffic")
include(":feature:settings")
