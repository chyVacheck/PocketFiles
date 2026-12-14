
plugins {
	// Apply the java-library plugin for API and implementation separation.
	`java-library`

	// Apply the Maven publish plugin to publish the library to Maven Central.
	id("com.vanniktech.maven.publish") version "0.37.0"
}

group = "com.chyvacheck"

// При обычной разработке используется SNAPSHOT-версия.
// Для релиза версия будет передаваться через:
// -PreleaseVersion=0.2.0
version =
	providers
		.gradleProperty("releaseVersion")
		.orElse(providers.gradleProperty("snapshotVersion"))
		.get()

repositories {
	// Use Maven Central for resolving dependencies.
	mavenCentral()
}

dependencies {
	// Use JUnit Jupiter for testing.
	api(project(":pocket-files-core"))
	testRuntimeOnly(project(":pocket-files-filesystem"))
	api("org.mongodb:mongodb-driver-sync:5.6.0")
	testImplementation(libs.junit.jupiter)
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")

}

// Apply a specific Java toolchain to ease working on different environments.
java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

tasks.named<Test>("test") {
	// Use JUnit Platform for unit tests.
	useJUnitPlatform { excludeTags("mongo-integration") }
}


tasks.jar {
	archiveBaseName.set("pocket-files-mongo")
}

mavenPublishing {
	// Добавляет Sonatype Central Portal как цель публикации.
	// Релиз после загрузки подтверждаем вручную в Central Portal.
	publishToMavenCentral(automaticRelease = false)

	// Maven Central требует подпись каждого публикуемого артефакта.
	signAllPublications()

	// Итоговые координаты:
	// com.chyvacheck:pocket-files-mongo:<version>
	coordinates(
		group.toString(),
		"pocket-files-mongo",
		version.toString(),
	)

	pom {
		name.set("PocketFiles MongoDB")

		description.set(
			"MongoDB metadata adapter for PocketFiles.",
		)

		inceptionYear.set("2026")

		url.set(
			"https://github.com/chyVacheck/PocketFiles",
		)

		licenses {
			license {
				name.set("MIT License")
				url.set(
					"https://github.com/chyVacheck/PocketFiles/blob/main/LICENSE",
				)
				distribution.set("repo")
			}
		}

		developers {
			developer {
				id.set("chyVacheck")
				name.set("Dmytro Shakh")
				email.set("dmytro.4or.dev@gmail.com")
				url.set("https://github.com/chyVacheck")
			}
		}

		scm {
			url.set(
				"https://github.com/chyVacheck/PocketFiles",
			)

			connection.set(
				"scm:git:https://github.com/chyVacheck/PocketFiles.git",
			)

			developerConnection.set(
				"scm:git:ssh://git@github.com/chyVacheck/PocketFiles.git",
			)
		}
	}
}

tasks.register<Test>("mongoIntegrationTest") {
	description = "Runs metadata lifecycle tests on a real MongoDB replica set (POCKETFILES_TEST_MONGO_URI)."
	group = "verification"
	testClassesDirs = sourceSets.test.get().output.classesDirs
	classpath = sourceSets.test.get().runtimeClasspath
	javaLauncher.set(tasks.named<Test>("test").flatMap { it.javaLauncher })
	useJUnitPlatform { includeTags("mongo-integration") }
	outputs.upToDateWhen { false }
}
