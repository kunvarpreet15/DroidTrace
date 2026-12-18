plugins {
    kotlin("jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":adb-core"))
    implementation(project(":parsers"))
    implementation(project(":diagnostics-core"))
    testImplementation(kotlin("test"))
}
