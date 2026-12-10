plugins {
	application
	java
}

group = "com.chyvacheck"

val pocketFilesVersion =
	providers
		.gradleProperty("releaseVersion")
		.orElse(providers.gradleProperty("snapshotVersion"))
		.get()

version = pocketFilesVersion

repositories {
	mavenCentral()
}

dependencies {
	// Benchmark the current local PocketFiles Core module.
	implementation(project(":pocket-files-sqlite"))
	implementation(project(":pocket-files-filesystem"))

	// Benchmark module tests.
	testImplementation(libs.junit.jupiter)
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

application {
	mainClass.set(
		"com.chyvacheck.pocketfiles.benchmark.BenchmarkMain",
	)

	applicationDefaultJvmArgs =
		listOf(
			"-DpocketFilesBenchmark.version=$pocketFilesVersion",
		)
}

tasks.named<Test>("test") {
	useJUnitPlatform()
}

// A readable alias for the Application plugin's built-in run task.
tasks.register("benchmark") {
	group = "benchmark"
	description = "Runs the PocketFiles end-to-end benchmark"

	dependsOn(tasks.named("run"))
}
