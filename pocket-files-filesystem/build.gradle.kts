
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
	api(project(":pocket-files-core"))
	// Use JUnit Jupiter for testing.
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
	useJUnitPlatform()
}

tasks.jar {
	archiveBaseName.set("pocket-files-filesystem")
}

mavenPublishing {
	// Добавляет Sonatype Central Portal как цель публикации.
	// Релиз после загрузки подтверждаем вручную в Central Portal.
	publishToMavenCentral(automaticRelease = false)

	// Maven Central требует подпись каждого публикуемого артефакта.
	signAllPublications()

	// Итоговые координаты:
	// com.chyvacheck:pocket-files-filesystem:<version>
	coordinates(
		group.toString(),
		"pocket-files-filesystem",
		version.toString(),
	)

	pom {
		name.set("PocketFiles Filesystem")

		description.set(
			"Local filesystem content adapter for PocketFiles.",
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
