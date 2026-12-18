plugins {
    kotlin("jvm")
    `java-library`
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    testImplementation(kotlin("test"))
}

tasks.test {
    val serial = providers.environmentVariable("DROIDTRACE_TEST_SERIAL").orElse("")
    inputs.property("deviceSerial", serial)
    outputs.upToDateWhen { serial.get().isBlank() }
    outputs.doNotCacheIf("Live ADB device") { serial.get().isNotBlank() }
}
