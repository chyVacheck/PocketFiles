./gradlew clean build -PreleaseVersion=0.1.1

./gradlew \
:pocket-files-core:publishToMavenLocal \
-PreleaseVersion=0.1.1

./gradlew clean \
:pocket-files-core:publishToMavenCentral \
-PreleaseVersion=0.1.1

For the unreleased 0.2 line, publish all library modules together: core,
filesystem, SQLite and MongoDB. SQLite declares the filesystem artifact as a
runtime dependency. Verify snapshot wiring locally with
`./gradlew publishToMavenLocal -x signMavenPublication` before signing a release.

The benchmark and all library modules use the same `snapshotVersion` from
`gradle.properties`. `-PreleaseVersion=…` overrides it for the whole build.
