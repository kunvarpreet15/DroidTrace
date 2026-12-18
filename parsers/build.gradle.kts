plugins {
    kotlin("jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":diagnostics-core"))
    testImplementation(kotlin("test"))
}
