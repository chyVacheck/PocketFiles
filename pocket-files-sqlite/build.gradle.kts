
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
	runtimeOnly(project(":pocket-files-filesystem"))
	testImplementation(project(":pocket-files-filesystem"))
	implementation("org.xerial:sqlite-jdbc:3.46.1.0")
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
	useJUnitPlatform { excludeTags("large-file-smoke") }
}

tasks.register<Test>("largeFileSmokeTest") {
	description = "Saves and reopens a 3 GiB file with a 128 MiB heap (requires about 6 GiB free disk space)."
	group = "verification"
	testClassesDirs = sourceSets.test.get().output.classesDirs
	classpath = sourceSets.test.get().runtimeClasspath
	javaLauncher.set(tasks.named<Test>("test").flatMap { it.javaLauncher })
	maxHeapSize = "128m"
	useJUnitPlatform { includeTags("large-file-smoke") }
	outputs.upToDateWhen { false }
}

tasks.jar {
	archiveBaseName.set("pocket-files-sqlite")
}

mavenPublishing {
	// Добавляет Sonatype Central Portal как цель публикации.
	// Релиз после загрузки подтверждаем вручную в Central Portal.
	publishToMavenCentral(automaticRelease = false)

	// Maven Central требует подпись каждого публикуемого артефакта.
	signAllPublications()

	// Итоговые координаты:
	// com.chyvacheck:pocket-files-sqlite:<version>
	coordinates(
		group.toString(),
		"pocket-files-sqlite",
		version.toString(),
	)

	pom {
		name.set("PocketFiles SQLite")

		description.set(
			"SQLite metadata adapter for PocketFiles.",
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
