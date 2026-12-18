plugins {
    kotlin("jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":adb-core"))
    implementation(project(":parsers"))
    api(project(":diagnostics-core"))
    testImplementation(kotlin("test"))
}
