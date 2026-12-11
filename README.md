<p align="center">
    <picture>
        <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.webp">
        <img src="docs/assets/banner-light.png" alt="PocketFiles: File management, built for Java.">
    </picture>
</p>

<p align="center">
    <a href="https://github.com/chyVacheck/PocketFiles/actions/workflows/build.yml">
        <img
            src="https://github.com/chyVacheck/PocketFiles/actions/workflows/build.yml/badge.svg"
            alt="Build"
        >
    </a>
    <a href="https://central.sonatype.com/artifact/com.chyvacheck/pocket-files-core">
        <img
            src="https://img.shields.io/maven-central/v/com.chyvacheck/pocket-files-core"
            alt="Maven Central"
        >
    </a>
    <a href="LICENSE">
        <img
            src="https://img.shields.io/github/license/chyVacheck/PocketFiles"
            alt="License"
        >
    </a>
</p>

<p align="center">
    Reusable file management infrastructure for Java applications.
</p>

<p align="center">
    English · <a href="README.ru.md">Русский</a> · <a href="README.uk.md">Українська</a>
</p>

---

## Overview

PocketFiles is a reusable file management infrastructure that treats files as independent building blocks instead of implementation details of business entities.

Rather than tightly coupling files to invoices, users, products or other domain models, PocketFiles introduces an architecture where physical files, business usages and storage operations are separated.

This makes it possible to build applications that remain independent from storage details while keeping file management centralized, maintainable and reusable.

---

## Why PocketFiles?

In many applications, file management is implemented separately for every business entity.

For example:

- invoices store attachments;
- users store avatars;
- companies store logos;
- products store images;
- emails store attachments.

As a result, every module eventually implements the same responsibilities:

- file uploads;
- validation;
- metadata management;
- storage paths;
- deletion rules;
- lifecycle management;
- deduplication;
- access to stored content.

PocketFiles takes a different approach.

Instead of designing file management around business entities, it is designed around files themselves.

```text
Business Entity
       │
       ▼
  File Usage
       │
       ▼
 Physical File
       │
       ▼
    Storage
```

Business applications work with **File Usage** identifiers, while PocketFiles manages physical files and storage internally.

A single physical file can safely be used in multiple business contexts without duplicating its binary content.

> **PocketFiles treats files as infrastructure, not as implementation details of business entities.**

---

## Core Concepts

### Physical File

A physical file represents the actual stored binary object together with its technical metadata.

Typical metadata includes:

- UUID;
- original file name;
- MIME type;
- extension;
- SHA-256 checksum;
- file size;
- relative storage path;
- creation timestamp;
- lifecycle status.

A physical file exists independently from any business entity.

### File Usage

A file usage represents the relationship between a physical file and an external business object.

Examples include:

- invoice attachment;
- employee document;
- company logo;
- product image;
- email attachment.

Business code works with file usages instead of physical files.

This allows:

- one physical file to be reused multiple times;
- duplicated binary content to be avoided;
- business entities to remain independent from storage paths;
- lifecycle management to be centralized;
- storage implementations to evolve independently.

---

## Design Principles

PocketFiles is built around several core principles:

- files are infrastructure, not business objects;
- one physical file can have multiple usages;
- business logic should not depend on storage details;
- metadata belongs to the infrastructure layer;
- reuse should be preferred over duplication;
- file lifecycle operations should be explicit;
- public APIs should remain predictable.

---

## Installation

PocketFiles Core is available from Maven Central.

Published version shown below:

```text
0.1.1
```

Current development version:

```text
0.2.0-SNAPSHOT
```

> The Maven Central examples below use `0.1.1`. The rest of this guide
> describes the unreleased `0.2.0-SNAPSHOT` checkout. In particular, the
> separate SQLite adapter, `MetadataException`, SHA-256 layout, and
> `maxFileSizeBytes` are not part of the `0.1.1` examples.

Maven coordinates:

```text
com.chyvacheck:pocket-files-core:0.1.1
```

### Gradle Kotlin DSL (0.1.1)

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("com.chyvacheck:pocket-files-core:0.1.1")
}
```

### Gradle Groovy DSL (0.1.1)

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation "com.chyvacheck:pocket-files-core:0.1.1"
}
```

### Maven (0.1.1)

```xml
<dependency>
    <groupId>com.chyvacheck</groupId>
    <artifactId>pocket-files-core</artifactId>
    <version>0.1.1</version>
</dependency>
```

Published artifacts are available at:

https://repo1.maven.org/maven2/com/chyvacheck/pocket-files-core/0.1.1/

---

## Requirements

- Java 21 or later
- Read and write access to the local filesystem
- Gradle 9 or later when building PocketFiles from source

---

### Development build (0.2.0-SNAPSHOT)

[Publish to Maven Local](#building-from-source), then add the SQLite adapter
and the local repository in your application:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("com.chyvacheck:pocket-files-sqlite:0.2.0-SNAPSHOT")
}
```

With Maven, use group ID `com.chyvacheck`, artifact ID `pocket-files-sqlite`,
and version `0.2.0-SNAPSHOT` after the same local publication.

## Modules in 0.2.0-SNAPSHOT

| Module | Purpose |
| --- | --- |
| `pocket-files-core` | File and usage lifecycle, SHA-256 deduplication and adapter contracts. |
| `pocket-files-filesystem` | Stores file bytes on the local filesystem. |
| `pocket-files-sqlite` | SQLite metadata adapter; pulls in filesystem storage at runtime. |
| `pocket-files-mongo` | MongoDB metadata adapter; add the filesystem adapter to store bytes on disk. |
| `pocket-files-benchmark` | Standalone performance tool, not an application dependency. |

## Filesystem adapter (development)

In 0.2, local file storage is provided by `pocket-files-filesystem`.
`pocket-files-core` does not load a concrete filesystem or database adapter
as a dependency. The SQLite starter brings the filesystem adapter at runtime,
so `PocketFiles.create(config)` still works with the same dependency and
directory. Existing files, metadata and recovery receipts do not need migration.

With MongoDB or a custom metadata backend, add
`com.chyvacheck:pocket-files-filesystem` at the same version
(`runtimeOnly` for discovery, or `implementation` for explicit wiring).
`PocketFiles.createWithStore(config, store)` discovers the sole content adapter.
For explicit wiring:

```java
import com.chyvacheck.pocketfiles.storage.FileSystemStorage;

var files = PocketFiles.createWithAdapters(store, new FileSystemStorage(config));
```

`open().absolutePath()` is still a local-filesystem API. S3 is not implemented;
it will need a stream-based open contract rather than a synthesized local path.

## Metadata Backends

Starting with the unreleased 0.2 line, `pocket-files-core` has no SQLite
driver dependency. Add `com.chyvacheck:pocket-files-sqlite` at the same
version to use SQLite; it brings in Core transitively. The published 0.1.1
dependency above still includes SQLite.

`PocketFiles.create(config)` discovers a single backend on the classpath.
To select a backend explicitly, including a custom implementation of
`MetadataStore`, call `PocketFiles.createWithStore(config, store)`.
SQLite keeps using the same `metadata.db` and schema; existing files do not
need to move. Use the checked `MetadataException` for metadata failures;
SQLite retains the original JDBC exception as its cause. Callers migrating from the previous
API should replace catches of `SQLException` around PocketFiles calls. File I/O
continues to use `IOException`. Callbacks receive metadata operations rather
than JDBC connections. A write callback must not be retried automatically.

## Quick Start

Create a `PocketFilesConfig` and initialize the main facade:

```java
import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

import java.nio.file.Path;

PocketFilesConfig config = PocketFilesConfig.builder()
        .baseDirectory(Path.of("./pocket-files"))
        .build();

PocketFiles pocketFiles = PocketFiles.create(config);
```

The standard SHA-256 `2 + 1` path layout is used by default.

For a SHA-256 value beginning with:

```text
185...
```

the physical file is stored under:

```text
18/5/physical-file-uuid.ext
```

PocketFiles initializes the required local storage structure:

```text
pocket-files/
├── files/
├── .tmp/
└── metadata.db
```

The active path layout affects only newly created physical files. Existing
files continue to use the immutable `relativePath` stored in metadata.

---

## MongoDB metadata (development)

The optional `pocket-files-mongo` module stores metadata in MongoDB 6.0+
configured as a replica set. File bytes still live in your local storage
directory. Add `pocket-files-filesystem` alongside the MongoDB adapter when
using local content storage. Neither adapter is published in the 0.2 line yet.

```java
import com.chyvacheck.pocketfiles.mongo.MongoMetadataStore;

// mongoClient is supplied and closed by the application.
var files = PocketFiles.createWithStore(config,
        new MongoMetadataStore(mongoClient, "pocketfiles"));
```

Use one dedicated database per logical storage root. Do not share it between
different local directories. The adapter does not import SQLite data and does
not change SQLite's default factory. Metadata writes in one MongoDB database
are serialized to protect deduplication and recovery.

To run the integration suite, set `POCKETFILES_TEST_MONGO_URI` to an isolated
test replica set, then run `./gradlew :pocket-files-mongo:mongoIntegrationTest`.
The suite creates and removes randomly named test databases.

---

## Saving a File

Save a file using the minimum required information:

```java
import com.chyvacheck.pocketfiles.service.SaveFileCommand;
import com.chyvacheck.pocketfiles.service.SaveFileResult;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

Path sourcePath = Path.of("./documents/invoice.pdf");

UUID fileUsageUuid;

try (InputStream inputStream = Files.newInputStream(sourcePath)) {
    SaveFileResult result = pocketFiles.save(
            SaveFileCommand.at(
                    inputStream,
                    "invoice.pdf"
            )
    );

    fileUsageUuid = result.fileUsageMetadata().uuid();

    System.out.println(fileUsageUuid);
}
```

PocketFiles:

1. stages the stream, counting bytes and calculating SHA-256 in one pass;
2. checks for reusable content with the same hash and size;
3. stores or reuses the physical file and creates a new usage.

Business code should store the returned file usage UUID.

---

### Interrupted saves

For new physical files, PocketFiles records the planned destination in
`.save-recovery` before publishing bytes. When SQLite cannot acknowledge a
save, PocketFiles checks its reserved usage UUID: a committed save is
returned normally; an unverified outcome never causes the bytes to be
deleted. On startup, recovery skips active attempts and reconciles stale
receipts: it preserves committed content and removes an uncommitted
candidate. Do not copy the journal to an unrelated metadata database.
A fresh caller retry is a new usage, not an idempotency key. This protects
against process interruptions; it is not a filesystem-wide power-loss guarantee.

## Saving Business Usage Metadata

A file can be saved together with metadata describing how it is used by the application:

```java
UUID fileUsageUuid;

try (InputStream inputStream = Files.newInputStream(sourcePath)) {
    SaveFileResult result = pocketFiles.save(
            SaveFileCommand.at(
                    inputStream,
                    "invoice.pdf",
                    "application/pdf",
                    "invoice",
                    "Invoice",
                    "INV-2026-001",
                    "Customer invoice",
                    """
                    {
                      "source": "billing"
                    }
                    """
            )
    );

    fileUsageUuid = result.fileUsageMetadata().uuid();
}
```

The available usage fields are:

- `usageType` — describes how the file is used;
- `ownerType` — identifies the type of business object;
- `ownerId` — identifies the concrete business object;
- `displayName` — optional human-readable name;
- `metadataJson` — optional application-specific JSON metadata.

These fields describe the business relationship and do not affect the identity of the physical file.

---

## Opening a File

Open a physical file through its file usage identifier:

```java
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

try (InputStream inputStream = Files.newInputStream(pocketFiles.open(fileUsageUuid).absolutePath())) {
    Files.copy(inputStream, Path.of("./downloaded-invoice.pdf"));
}
```

PocketFiles resolves the path from the file usage UUID. The caller opens and
closes the stream.

---

## Upload Size Limit

Set `.maxFileSizeBytes(3L * 1024 * 1024 * 1024)` on the configuration builder
for a 3 GiB limit. With no setting, the default is `Long.MAX_VALUE` bytes.
The limit is inclusive and applies to each save, including duplicates. An
oversized stream raises `FileSizeLimitExceededException` (an `IOException`)
as soon as the first excess byte is read. PocketFiles removes the temporary
file without creating file metadata and leaves the input stream open.
This setting is not a storage quota or an HTTP request limit.

Run the optional 3 GiB smoke test with `./gradlew :pocket-files-sqlite:largeFileSmokeTest`.
It uses a 128 MiB Java heap and requires about 6 GiB of free disk space.

## File Deduplication

PocketFiles calculates the SHA-256 checksum and byte count while writing the
upload to a temporary file. It uses a fixed-size buffer and does not reread
the file to determine its identity.

PocketFiles identifies reusable physical files using:

- SHA-256 checksum;
- file size.

When identical binary content is saved more than once:

- the existing physical file is reused;
- a new file usage is created;
- the binary content is not stored again.

```text
Invoice A ──────┐
                │
Invoice B ──────┼──▶ Physical File
                │
Email ──────────┘
```

Each business context receives its own file usage identifier while sharing the same physical binary object.

File names and business metadata do not affect binary deduplication. If an
existing metadata record points to missing content or the file size no longer
matches, saving fails without creating a new usage. Restore the stored
content before retrying.

---

## File Lifecycle

PocketFiles separates the lifecycle of a file usage from the lifecycle of its physical file.

Available operations:

```java
pocketFiles.delete(fileUsageUuid);
pocketFiles.restore(fileUsageUuid);
// Requires a deleted usage and no active usages of the same physical file.
pocketFiles.purge(fileUsageUuid);
```

SQLite records a durable `PURGING` claim before deleting bytes. Once claimed,
the physical file cannot be restored or reused by a save of the same content.
If deletion or finalization fails, retry `purge` with the same usage UUID;
the operation is idempotent. Do not mix older library versions that do not
recognize `PURGING` with newer instances against the same store.

The lifecycle is intentionally explicit:

```text
save
  ↓
ACTIVE Physical File
ACTIVE File Usage

delete last active usage
  ↓
ORPHANED Physical File
DELETED File Usage

restore
  ↓
ACTIVE Physical File
ACTIVE File Usage

purge
  ↓
PURGING Physical File
  ↓
DELETED Physical File
DELETED File Usage
binary removed from storage
```

### Delete

`delete` marks the referenced file usage as `DELETED`.

When the physical file has no remaining active file usages, the physical file becomes `ORPHANED`.

The binary content remains in storage and can still be restored.

### Restore

`restore` marks a deleted file usage as `ACTIVE`.

When its physical file is `ORPHANED`, the physical file is also returned to the `ACTIVE` state.

A physical file that has already been permanently deleted cannot be restored.

### Purge

`purge` permanently removes the binary content from storage and marks the physical file metadata as `DELETED`.

Before a file can be purged:

- the referenced file usage must be `DELETED`;
- the physical file must be `ORPHANED`;
- the physical file must not have any active usages.

File usage metadata remains available as a historical record after the binary content has been purged.

---

## Storage Structure

By default, PocketFiles distributes physical files using the standard
SHA-256 `2 + 1` layout:

```text
base-directory/
├── files/
│   └── 18/
│       └── 5/
│           └── physical-file-uuid.pdf
├── .tmp/
└── metadata.db
```

The first directory contains the first two SHA-256 characters. The second
directory contains the next one SHA-256 character.

The default configuration is equivalent to:

```java
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;

PocketFilesConfig config = PocketFilesConfig.builder()
        .baseDirectory(Path.of("./pocket-files"))
        .filePathLayout(Sha256FilePathLayout.standard())
        .build();
```

### Custom SHA-256 layout

Alternative segment profiles can be configured explicitly:

```java
PocketFilesConfig config = PocketFilesConfig.builder()
        .baseDirectory(Path.of("./pocket-files"))
        .filePathLayout(Sha256FilePathLayout.at(2, 2))
        .build();
```

For a SHA-256 value beginning with `185f...`, the `2 + 2` profile produces:

```text
18/5f/physical-file-uuid.ext
```

The standard `2 + 1` profile provides `4,096` possible leaf directories and
should be used unless a deployment has a documented reason to select another
profile.

### Date-based layout

Date-based storage remains available through explicit configuration:

```java
import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;

PocketFilesConfig config = PocketFilesConfig.builder()
        .baseDirectory(Path.of("./pocket-files"))
        .filePathLayout(DateFilePathLayout.at(DirectoryDepth.DAY))
        .build();
```

Available date depths:

- `YEAR`
- `MONTH`
- `DAY`
- `HOUR`

Changing the configured layout does not move existing files. Save creates new
physical files using the active layout, while open, delete, restore and purge
continue to resolve existing files through their stored `relativePath`.

---

## Metadata Persistence

The SQLite adapter stores metadata in a local SQLite database:

```text
metadata.db
```

The database contains information about:

- physical files;
- file usages;
- lifecycle statuses;
- SHA-256 checksums;
- storage paths;
- ownership metadata;
- creation and deletion timestamps.

Application code does not need to work with the database directly.

---

## Benchmark Storage

The benchmark requires a new storage directory for every run. When supplying
`--storage=...`, choose a path that does not exist. Do not point it at
application data.

## Building from Source

Clone the repository:

```bash
git clone https://github.com/chyVacheck/PocketFiles.git
cd PocketFiles
```

Build the project and run all tests:

```bash
./gradlew clean build
```

The regular suite includes SQLite lifecycle scenarios with fixed random seeds,
overlapping uploads, and recovery after a separate test JVM stops during save.
The [3 GiB smoke test](#upload-size-limit) runs separately.

Generate Javadoc:

```bash
./gradlew :pocket-files-core:javadoc
```

Publish the library to the local Maven repository:

```bash
./gradlew publishToMavenLocal -x signMavenPublication
```

The generated JAR files are available in:

```text
pocket-files-core/build/libs/
pocket-files-filesystem/build/libs/
pocket-files-sqlite/build/libs/
pocket-files-mongo/build/libs/
```

---

## Project Status

🟢 **Active development**

The current development branch targets `0.2.0` and introduces configurable
date-based and SHA-256-based path layouts. The standard SHA-256 `2 + 1`
profile is the default for newly created physical files.

The project already provides a functional core for local file management,
metadata persistence, file usage relationships, lifecycle operations and
binary deduplication.

The public API is still evolving and should not yet be considered stable.
Breaking changes may occur between `0.x` releases.

---

## Roadmap

- [x] Physical file management
- [x] File usages
- [x] Local storage provider
- [x] SQLite metadata persistence
- [x] SHA-256 file deduplication
- [x] Delete, restore and purge lifecycle
- [x] Maven Central publication
- [x] Source and Javadoc artifacts
- [x] Configurable physical file path layouts
- [x] SHA-256-based storage distribution
- [ ] Crash recovery and concurrency-safe permanent cleanup
- [x] Separate local filesystem adapter
- [ ] S3 content adapter
- [ ] [MongoDB content adapter](docs/adr/ADR-005-mongodb-content-storage.md)
- [ ] PostgreSQL metadata adapter
- [x] [MongoDB metadata adapter](docs/adr/ADR-003-mongodb-metadata-adapter.md)
- [ ] Spring Boot Starter
- [ ] Configurable file validation
- [ ] Background orphan cleanup
- [ ] Additional metadata queries
- [ ] Extended documentation
- [ ] Integration examples

See the [proposed storage and PostgreSQL design](docs/adr/ADR-004-pluggable-blob-storage-and-postgresql.md).

---

## Contributing

PocketFiles is currently in active development.

Bug reports, feature proposals and discussions can be opened through GitHub Issues.

Before submitting code changes, build the project locally:

```bash
./gradlew clean build
```

---

## License

PocketFiles is licensed under the [MIT License](LICENSE).

Copyright © 2026 Dmytro Shakh.
