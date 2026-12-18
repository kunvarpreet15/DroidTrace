plugins {
    kotlin("jvm")
    application
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":collectors"))
    implementation(project(":insight-engine"))
    implementation(project(":report"))
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("droidtrace.desktop.MainKt")
    applicationName = "droidtrace-desktop"
}
