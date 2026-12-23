// Each group comes from one repository only, so that another one cannot serve a look-alike under the same coordinates.
// `exclusiveContent` works both ways: the repository serves only these groups and no other repository serves them.
// Not all of com.google is on Google's Maven (Dagger, Tink, KSP and Guava are on Maven Central).
pluginManagement {
    repositories {
        exclusiveContent {
            forRepository { google() }
            filter {
                includeGroupByRegex("androidx\\..+")
                includeGroupByRegex("com\\.android(\\..+)?")
                includeGroupByRegex("com\\.google\\.android\\..+")
                includeGroup("com.google.testing.platform")
            }
        }
        mavenCentral()
        // The only plugin that is published nowhere else.
        exclusiveContent {
            forRepository { gradlePluginPortal() }
            filter { includeGroupByRegex("org\\.jlleitschuh\\.gradle(\\..+)?") }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository { google() }
            filter {
                includeGroupByRegex("androidx\\..+")
                includeGroupByRegex("com\\.android(\\..+)?")
                includeGroupByRegex("com\\.google\\.android\\..+")
                includeGroup("com.google.testing.platform")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "WeBeepAndroid"
include(":app")
include(":baselineprofile")
