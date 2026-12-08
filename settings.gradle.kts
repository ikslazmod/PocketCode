pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "PocketCode"
include(":app")
include(":agent-kit:pi-ai")
include(":agent-kit:pi-agent")
include(":agent-kit:pi-mcp")
include(":agent-kit:pi-coding-agent")
