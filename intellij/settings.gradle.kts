// A build of its own: the IntelliJ Platform it compiles against is a large
// download the app's build does not need.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "contextswitcher-intellij"
