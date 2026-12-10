
plugins {
	// Apply the foojay-resolver plugin to allow automatic download of JDKs
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "pocket-files"
include("pocket-files-core")
include("pocket-files-sqlite")
include("pocket-files-benchmark")
include("pocket-files-mongo")
include("pocket-files-filesystem")
