# ADR-004: Pluggable blob storage and PostgreSQL metadata

- **Status:** Filesystem extraction implemented; remote storage and PostgreSQL proposed
- **Date:** 2026-12-10
- **Scope:** Separate content and metadata adapters without changing stored data.

## Separate the two extension points

- **Metadata:** keep `MetadataStore` as the backend-neutral SPI. Put JDBC,
  PostgreSQL schema migrations, and transaction mapping in
  `pocket-files-postgresql`. Borrow the application's `DataSource`; do not
  close it or reintroduce JDBC types into Core.
- **File bytes:** `ContentStorage` isolates staging, publication, lookup,
  deletion and durable recovery. `pocket-files-filesystem` implements it
  with the current layout. Core orchestrates deduplication and lifecycle,
  while the filesystem computes SHA-256 and enforces the upload limit
  during its single streaming write. The recovery journal reconciles
  against an authoritative result from `MetadataStore`.

This first boundary still uses path-based DTOs; opaque object keys and
streams belong to the subsequent remote storage contract, not this extraction.

The current `OpenFileResult.absolutePath()` is local-specific. Retain the
existing API for local callers during extraction. Design an explicit
stream-based open method before adding S3; don't return fake paths or
silently download S3 objects into temporary files.

## Prerequisites and validation order

1. **Done in SQLite:** commit a `PURGING` claim before deleting bytes and
   block save/restore from reusing a claimed record. A retry of the same usage
   UUID resumes deletion or finalization; no background recovery runs yet.
   The integration tests use separate connections and interrupt finalization.
2. **Done for local storage with SQLite:** record a save intent before
   publication and reconcile on startup with authoritative usage lookup.
   Test interruption before and after publication and after DB commit.
   Revisit uncertain publish/commit outcomes when implementing remote adapters.
3. **Done:** extract the local adapter and preserve existing paths,
   receipt format and SQLite defaults. Run a stream-based contract against later providers. For S3
   verify multipart failure cleanup and repeated publication/deletion; don't
   assume a filesystem rename, or treat an S3 ETag as SHA-256.
4. Implement PostgreSQL with explicit schema initialization/versioning, a
   unique reusable hash+size identity, and transaction tests for competing
   saves and purge/restore. Exercise the same metadata contract as SQLite
   against a real PostgreSQL server; PostgreSQL and S3 remain independent.

Back up metadata and binaries together and test recovery before changing the
store of an existing deployment. Cross-backend migration is a separate task.
