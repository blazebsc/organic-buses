rootProject.name = "OrganicBuses"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Local Organic Maps SDK build (publishSdkForChecks in a sibling organicmaps checkout)
        maven {
            val candidates = listOfNotNull(
                System.getenv("ORGANIC_MAPS_SDK_REPO"),
                gradle.startParameter.projectProperties["organicMapsSdkRepo"],
                "../organicmaps/android/build/sdk-check/repository",
                "../../organicmaps/android/build/sdk-check/repository",
            )
            val sdkRepo = candidates.firstOrNull { java.io.File(it).exists() } ?: candidates.last()
            url = uri(sdkRepo)
            content { includeGroup("app.organicmaps.sdk") }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

include(":app:androidApp")
include(":app:desktopApp")
include(":app:shared")
// webApp needs the js/wasm targets back; excluded for the map-first v1
// include(":app:webApp")
include(":core")
include(":server")