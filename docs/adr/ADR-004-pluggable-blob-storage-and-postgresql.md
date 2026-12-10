# ADR-004: Pluggable blob storage and PostgreSQL metadata

- **Status:** Proposed
- **Date:** 2026-12-10
- **Scope:** Next steps after SQLite extraction; no new module is shipped by this ADR.

## Separate the two extension points

- **Metadata:** keep `MetadataStore` as the backend-neutral SPI. Put JDBC,
  PostgreSQL schema migrations, and transaction mapping in
  `pocket-files-postgresql`. Borrow the application's `DataSource`; do not
  close it or reintroduce JDBC types into Core.
- **File bytes:** design a `BlobStore` SPI for staging, publishing under an
  opaque key, opening, checking existence and length, and deleting. Implement
  it first in `pocket-files-storage-local` with the current layout. Core owns
  size limits, SHA-256, deduplication and lifecycle; adapters own storage I/O.
  An S3 implementation comes later, without changing metadata adapters.

The current `OpenFileResult.absolutePath()` is local-specific. Retain the
existing API for local callers during extraction. Design an explicit
stream-based open method before adding S3; don't return fake paths or
silently download S3 objects into temporary files.

## Prerequisites and validation order

1. **Done in SQLite:** commit a `PURGING` claim before deleting bytes and
   block save/restore from reusing a claimed record. A retry of the same usage
   UUID resumes deletion or finalization; no background recovery runs yet.
   The integration tests use separate connections and interrupt finalization.
2. Define recovery across blob publication and metadata commit. Test
   interruption both before and after each durable transition. In particular,
   if commit outcome is unknown, reconcile it before deleting stored bytes.
   Neither a DB transaction nor filesystem rename alone can guarantee both.
3. Extract the local adapter with compatibility tests for existing paths and
   call sites. Run the same blob contract against later providers. For S3
   verify multipart failure cleanup and repeated publication/deletion; don't
   assume a filesystem rename, or treat an S3 ETag as SHA-256.
4. Implement PostgreSQL with explicit schema initialization/versioning, a
   unique reusable hash+size identity, and transaction tests for competing
   saves and purge/restore. Exercise the same metadata contract as SQLite
   against a real PostgreSQL server; PostgreSQL and S3 remain independent.

Back up metadata and binaries together and test recovery before changing the
store of an existing deployment. Cross-backend migration is a separate task.
