plugins {
    kotlin("jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":diagnostics-core"))
    implementation(project(":insight-engine"))
    testImplementation(kotlin("test"))
}
