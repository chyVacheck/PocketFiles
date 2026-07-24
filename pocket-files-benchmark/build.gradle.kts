plugins {
	application
	java
}

group = "com.chyvacheck"

val pocketFilesVersion =
	providers
		.gradleProperty("releaseVersion")
		.orElse("0.1.2-SNAPSHOT")
		.get()

version = pocketFilesVersion

repositories {
	mavenCentral()
}

dependencies {
	// Benchmark the current local PocketFiles Core module.
	implementation(project(":pocket-files-core"))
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

// A readable alias for the Application plugin's built-in run task.
tasks.register("benchmark") {
	group = "benchmark"
	description = "Runs the PocketFiles end-to-end benchmark"

	dependsOn(tasks.named("run"))
}
