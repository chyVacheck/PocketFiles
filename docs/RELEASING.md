# Releasing PocketFiles 0.2.0

Publish the four library artifacts from the same commit at the same version:
`pocket-files-core`, `pocket-files-filesystem`, `pocket-files-sqlite` and
`pocket-files-mongo`. Do not publish the benchmark application. MongoDB
stores metadata only; file bytes remain on the filesystem.

## Verify the tagged build

Use Java 21. Run the normal build, then run MongoDB integration tests on an
isolated MongoDB 6.0+ replica set:

```sh
./gradlew clean build -PreleaseVersion=0.2.0
POCKETFILES_TEST_MONGO_URI='mongodb://127.0.0.1:27018/?replicaSet=pocketfiles-test' \
  ./gradlew :pocket-files-mongo:mongoIntegrationTest -PreleaseVersion=0.2.0
```

With signing configured, use `./gradlew publishToMavenLocal -PreleaseVersion=0.2.0`
to check that the JAR, sources, Javadoc, POM and signatures exist for every
module. In a separate Java 21 consumer, verify that depending only on SQLite
brings in Core and filesystem storage at version 0.2.0. Never use Maven Local
as evidence that the version is available from Central.

## Stage and publish

1. Confirm that the release tag points to the tested commit and that the
   version has not already been published.
2. In [Central Portal](https://central.sonatype.com/), use the existing
   `com.chyvacheck` namespace and a [publisher user token](https://central.sonatype.org/publish/generate-portal-token/).
   Configure the token and existing PGP signing key only on the release
   machine. Follow the [plugin signing instructions](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).
   Never put token values or private key material in the repository.
3. From the release tag, run **only when staging is authorized**:

   ```sh
   ./gradlew publishToMavenCentral -PreleaseVersion=0.2.0
   ```

   The build uses manual release mode. In Central Portal, verify that all four
   modules and signatures passed validation before publishing the deployment.
4. Verify that all four coordinates can be resolved from Central, then publish
   the GitHub release notes for the same tag. Do not describe the artifacts as
   published while a deployment is only staged.
