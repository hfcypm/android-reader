pluginManagement {
    includeBuild("build-logic")
    repositories {
        maven {
            isAllowInsecureProtocol = true
            url = uri("http://maven.aliyun.com/nexus/content/groups/public/")
        }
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
        maven {
            isAllowInsecureProtocol = true
            url = uri("http://maven.aliyun.com/nexus/content/groups/public/")
        }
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

rootProject.name = "android-reader"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")

// Pure Kotlin foundation: no Android dependencies.
include(":core:common")
include(":core:model")
include(":core:domain")
include(":core:testing")

// Infrastructure implementations; invisible to feature modules.
include(":core:datastore")
include(":core:database")
include(":core:network")
include(":core:reader")
include(":core:data")

// Shared visual language and UI building blocks.
include(":core:designsystem")
include(":core:ui")

// Business features. Never depend on each other directly.
include(":feature:home")
include(":feature:mine")
