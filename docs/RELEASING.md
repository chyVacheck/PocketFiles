./gradlew clean build -PreleaseVersion=0.1.1

./gradlew \
:pocket-files-core:publishToMavenLocal \
-PreleaseVersion=0.1.1

./gradlew clean \
:pocket-files-core:publishToMavenCentral \
-PreleaseVersion=0.1.1
