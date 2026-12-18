plugins {
    base
    kotlin("jvm") version "2.5.0" apply false
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

allprojects {
    group = "droidtrace"
    version = "0.1.0-SNAPSHOT"

    pluginManager.withPlugin("org.jlleitschuh.gradle.ktlint") {
        ktlint {
            version.set("1.8.0")
        }
    }
}
