plugins {
    kotlin("jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":diagnostics-core"))
    testImplementation(kotlin("test"))
}

sourceSets.test {
    resources.srcDir(rootProject.file("fixtures"))
}
