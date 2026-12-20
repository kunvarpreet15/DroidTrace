plugins {
    kotlin("jvm")
    application
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation("com.github.ajalt.clikt:clikt:5.0.3")
    implementation(project(":collectors"))
    implementation(project(":insight-engine"))
    implementation(project(":report"))
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("droidtrace.cli.MainKt")
    applicationName = "droidtrace"
}
