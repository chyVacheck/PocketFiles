# Changelog

All notable changes to PocketFiles will be documented in this file.

## [0.2.0]

### Added

- Separate Core, filesystem, SQLite metadata and MongoDB metadata artifacts.
- MongoDB metadata storage for MongoDB 6.0+ replica sets. File bytes remain on disk.
- Optional per-file size limit and a 3 GiB streaming smoke test.

- Configurable date-based and SHA-256-based physical file path layouts.
- Standard SHA-256 `2 + 1` layout through `Sha256FilePathLayout.standard()`.
- Configurable SHA-256 directory segment lengths.
- SHA-256 storage distribution and full file lifecycle integration tests.
- Validation report for hash-based physical file storage.

### Changed

- Move local file storage into `pocket-files-filesystem` without changing the existing on-disk layout or recovery receipts.
- SQLite brings in the filesystem adapter automatically; MongoDB and custom metadata integrations can add or supply it explicitly.
- Calculate SHA-256 and count bytes while staging uploads without rereading them.
- Move SQLite metadata persistence into the optional pocket-files-sqlite module.

- Changed the default physical file path layout from date-based directories to the standard SHA-256 `2 + 1` profile.
- Integrated configurable SHA-256 physical file paths into the staged storage flow, including path validation and failed-save cleanup.
- Updated storage benchmark expectations for hash-based directory distribution.
- Moved coded enum persistence utilities to a shared persistence package.

### Fixed

- Recover interrupted publications on startup and preserve committed bytes when the database acknowledgement is lost.

- Reserve orphaned bytes with a durable `PURGING` claim before deletion. A concurrent save or restore cannot reactivate a claimed file. An interrupted purge can be retried with the same usage UUID.

### Compatibility

- Adapters must implement atomic purge claim and finalization. Do not share stores with builds that do not recognize status code 6.

- PocketFiles and its metadata SPI now throw checked `MetadataException` rather than `SQLException`. SQLite retains the underlying JDBC exception as the cause. File I/O is reported as `IOException`.
- Existing physical files remain accessible through their stored `relativePath`.
- Changing the configured layout affects only newly created physical files.
- Date-based layouts remain available through explicit configuration.

## [0.1.1] - 2026-07-24

### Added

- Maven Central publication.
- Source and Javadoc artifacts.
- Signed release artifacts.

### Improved

- Public API JavaDocs.
- Storage path validation.

## [0.1.0] - 2026-07-24

### Added

- Local filesystem storage.
- SQLite metadata persistence.
- Physical files and file usages.
- SHA-256 file deduplication.
- Configurable date-based directory layout.
- File save and open operations.
- Soft delete and restore operations.
- Permanent file purge.
- Physical file lifecycle management.
- Public `PocketFiles` facade.
- Automated tests and GitHub Actions build.
