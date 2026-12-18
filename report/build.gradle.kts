plugins {
    kotlin("jvm")
    `java-library`
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":diagnostics-core"))
    implementation(project(":insight-engine"))
    testImplementation(kotlin("test"))
}
