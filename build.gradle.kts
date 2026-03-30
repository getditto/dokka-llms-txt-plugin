plugins {
    kotlin("jvm") version "2.1.0"
    `maven-publish`
}

group = "org.jetbrains.dokka"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    compileOnly("org.jetbrains.dokka:dokka-core:2.0.0")
    implementation("org.jetbrains.dokka:dokka-base:2.0.0")

    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(11)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "llms-txt-plugin"
            from(components["java"])
        }
    }
}
