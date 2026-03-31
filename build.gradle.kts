plugins {
    kotlin("jvm") version "2.1.0"
    `maven-publish`
}

group = "io.github.nickrobinson"
version = "0.2.0"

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
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/nickrobinson/dokka-llms-txt-plugin")
            credentials {
                username = project.findProperty("gpr.user") as String? ?: System.getenv("GITHUB_ACTOR")
                password = project.findProperty("gpr.key") as String? ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
    publications {
        create<MavenPublication>("maven") {
            artifactId = "dokka-llms-txt-plugin"
            from(components["java"])
        }
    }
}
