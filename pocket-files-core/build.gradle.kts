
plugins {
    // Apply the java-library plugin for API and implementation separation.
    `java-library`
    `maven-publish`
}

group = "com.chyvacheck"
version = "0.1.0"

repositories {
    // Use Maven Central for resolving dependencies.
    mavenCentral()
}

dependencies {
    // Use JUnit Jupiter for testing.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    implementation("org.xerial:sqlite-jdbc:3.46.1.0")
}

// Apply a specific Java toolchain to ease working on different environments.
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }

    withSourcesJar()
    withJavadocJar()
}

tasks.named<Test>("test") {
    // Use JUnit Platform for unit tests.
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName.set("pocket-files-core")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])

            artifactId = "pocket-files-core"

            pom {
                name.set("PocketFiles Core")
                description.set("Reusable file management infrastructure for Java applications.")
                url.set("https://github.com/chyVacheck/PocketFiles")

                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/license/mit")
                    }
                }

                developers {
                    developer {
                        id.set("chyVacheck")
                        name.set("Dmytro Shakh")
                        url.set("https://github.com/chyVacheck")
                    }
                }

                scm {
                    connection.set("scm:git:https://github.com/chyVacheck/PocketFiles.git")
                    developerConnection.set("scm:git:ssh://git@github.com/chyVacheck/PocketFiles.git")
                    url.set("https://github.com/chyVacheck/PocketFiles")
                }
            }
        }
    }

    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/chyVacheck/PocketFiles")

            credentials {
                username = System.getenv("GITHUB_ACTOR")
                    ?: findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN")
                    ?: findProperty("gpr.key") as String?
            }
        }
    }
}
