pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { mavenCentral() }
}

rootProject.name = "DroidTrace"
include(
    "adb-core",
    "diagnostics-core",
    "parsers",
    "collectors",
    "insight-engine",
    "report",
    "cli",
    "desktop",
)
