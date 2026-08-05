# Changelog

All notable changes to PocketFiles will be documented in this file.

## [Unreleased]

### Added

- Configurable date-based and SHA-256-based file path layouts.
- Configurable SHA-256 directory segment lengths.

### Changed

- Integrated configurable SHA-256 physical file paths into the staged storage flow, including path validation and failed-save cleanup.
- Moved coded enum persistence utilities to a shared persistence package.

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
