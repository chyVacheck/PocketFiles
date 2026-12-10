# ADR-003: MongoDB metadata adapter

- **Status:** Implemented in development (not released)
- **Date:** 2026-12-09
- **Scope:** PocketFiles metadata only

## Decision

Add an optional `pocket-files-mongo` module built on the MongoDB Java Sync
Driver. It implements the same metadata SPI as SQLite. The core depends on
neither driver. Leave binary data on the existing filesystem, with the same
staging, SHA-256 deduplication and file size limit. GridFS and moving blobs
between hosts are out of scope.

The application supplies its existing `MongoClient` and a dedicated database
to `MongoMetadataStore`, then uses
`PocketFiles.createWithStore(config, store)` with `pocket-files-filesystem` on
the runtime classpath. The adapter borrows the client;
the application closes it. Do not register Mongo for automatic discovery in
the first version: SQLite's existing `create(config)` continues to work even
when both adapters are installed. One Mongo database belongs to one logical
storage root; two independent local directories must not share it. The initial
deployment target is MongoDB 6.0 or later as a replica set, including a one-node
local replica set for tests. Fail early on standalone rather than falling back to non-atomic writes.

## Metadata and indexes

| Collection | Representation and indexes |
| --- | --- |
| `physical_files` | Internal numeric `_id` (BSON int64), unchanged public UUID (standard BSON UUID), relative path, hash, byte size (int64), status and audit timestamps. Unique indexes on UUID, relative path and the reusable `(sha256, sizeBytes)` identity. Reserve the identity during pending purge; release it only on completed deletion. A deleted record may remain for audit. |
| `file_usages` | Internal numeric `_id`, unchanged public UUID, `physicalFileId`, name, type, owner, status and timestamps. Unique UUID and an index on `(physicalFileId, status)` to check active links. |
| `counters` | One atomic int64 counter per collection, preserving the existing SPI. IDs need not be gapless. No Mongo `ObjectId` crosses the SPI. |

Use an explicit BSON mapper; persist timestamps as BSON dates and map back
to the existing epoch-millisecond values. Keep the two collections rather
than embedding all usages in the physical document: usages have their own
identity and can grow without a fixed bound. Create required indexes before
serving traffic. Put the schema version in the isolated metadata namespace
and reject an unknown version rather than silently reshaping data.

### Compact BSON schema (version 2)

- `physical_files`: `_id` internal int64, `ui` UUID, `on` original name, `rp` relative path,
  `mt` MIME type, `ex` extension, `sz` size in bytes, `sh` SHA-256, `st` status,
  `ca` created at, `sca` status changed at, `da` deleted at.
- `file_usages`: `_id` internal int64, `ui` UUID, `pf` physical file ID, `ut` usage type,
  `ot` owner type, `oi` owner ID, `dn` display name, `mj` metadata JSON, `st` status,
  `ca` created at, `da` deleted at.
- `counters`: `_id` stable service key, `v` version or numeric value depending on the record.

Optional values are omitted instead of storing BSON null. Restoring a usage
removes its deletion date. Index definitions and queries use the same compact
keys as the documents. The unreleased v1 format is rejected without implicit
conversion. Keep a database using that format intact until it is explicitly migrated.

## Prerequisites in the shared core

1. **Done:** Replaced checked `SQLException` in the SPI and PocketFiles facade with a
   backend-neutral checked `MetadataException`. Each adapter translates its
   own exceptions and preserves the original cause. Keep physical I/O errors
   as `IOException`. This is a source-level change for callers that catch only
   `SQLException`; document it in the release notes. Do not change the SQLite
   schema or use this refactor to change IDs.
2. Keep the write callback single-execution. It currently moves files, so do
   not use Mongo's transaction callback helper, which can rerun it. Use the
   explicit transaction API. Retry an ambiguous commit only for the same
   transaction; never rerun the file operation. Distinguish an unknown outcome
   from confirmed rollback: on unknown outcome, retain the blob and verify
   the stable usage UUID before deciding what can be cleaned. Translate
   retryable conflicts only after the outcome is known.
3. Close the race between `purge` and `save`/`restore`. Use a durable
   pending-purge state: claim with zero active usages, block reuse and restore
   while pending, unlink idempotently, then finalize. The implementation makes every writer update a single
   database-local fence within its transaction before invoking the callback.
   Claims and link mutations therefore cannot proceed against separate
   snapshots. This serializes writes within a database; independent databases
   do not share the fence. Save recovery takes that same fence before checking
   the usage UUID, so an earlier writer cannot commit after an absent result. If a process stops after claim or unlink, a later
   run resumes the pending operation. Do not advertise safe concurrent purge
   without exercising the claim, blocked reuse/restore, and resumable deletion.

Mongo transactions cover metadata, not filesystem changes. The first
release does not support active-active hosts with separate local disks and
does not automatically migrate existing SQLite stores. A later offline
migration must preserve UUIDs, relative paths and existing references.

## Implementation and acceptance

1. Extract the neutral exception and shared adapter contract tests, keeping
   existing SQLite behavior and running the current suite.
2. Implement the Mongo mapper, schema and read/write sessions. Under a real
   replica set, verify initialization, CRUD/status parity, rollback, UUID and
   int64 round trips (including size above 2 GiB), and independence from SQLite.
3. Verify parallel saves of identical content yield one physical blob and
   distinct usage IDs; a uniqueness conflict must not remove the winner's
   file. Test save/restore vs purge, ambiguous commits, and recovery after
   failure between Mongo and disk. Publication is gated on these lifecycle tests.

References: [MongoDB Java transaction API](https://www.mongodb.com/docs/drivers/java/sync/current/crud/transactions/),
[transaction retry semantics](https://www.mongodb.com/docs/manual/core/transactions-in-applications/),
[partial unique indexes](https://www.mongodb.com/docs/manual/core/index-partial/).

The local Mongo integration suite includes synthetic lost-acknowledgment
coverage after a successful database commit. It is not a failover or
disk power-loss test.
