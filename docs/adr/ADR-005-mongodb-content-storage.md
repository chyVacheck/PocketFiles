# ADR-005: MongoDB content storage

- **Status:** Proposed
- **Date:** 2026-12-11
- **Scope:** A MongoDB adapter for file bytes. Metadata providers remain independent.

## Decision proposal

Add `pocket-files-storage-mongo` beside `pocket-files-filesystem`.
Keep `pocket-files-mongo` as the metadata adapter. The new module depends on
Core and the MongoDB driver, not on the metadata adapter. Configure one content
backend for each PocketFiles instance. SQLite + MongoDB content and MongoDB +
MongoDB content must work without changing the domain API; switching an existing
installation to another backend is a separate migration.

Use **GridFS for all file sizes in the first version**. A single upload and read
path supports the existing large-file use case and avoids two recovery protocols.
Keep business metadata and indexes in the metadata adapter; do not put payloads
inside `physical_files`. A separate small-file `BinData` collection can be
benchmarked later, not enabled by default. [MongoDB documents the GridFS format
and its transaction limitations](https://www.mongodb.com/docs/manual/core/gridfs/).

## 1. Make the Core contract independent of disk paths

- Add a stream-based open operation by usage UUID. Return the metadata snapshot
  and a closeable stream; the caller owns closing it. Preserve the local
  `open().absolutePath()` behavior for existing filesystem callers. No fake
  paths and no silent downloads to temporary local files for remote storage.
- Replace `Path` in the provider-neutral parts of `StagedFile`, `StoredFile` and
  `ContentStorage` with an opaque staging handle and persisted content key.
  Preserve existing filesystem path values in the metadata store; define how
  the new adapter validates its keys. Save results must also work without a
  local path.
- Keep one-pass SHA-256 and max-size enforcement on the upload stream.
  Deduplication stays in Core/MetadataStore, keyed by SHA-256 and size.
  Keep filesystem layout, existing constructors and receipt recovery working.
  Run its regression suite before adding MongoDB storage.

## 2. Stage remote content once, then publish by reference

- Use a configured bucket and borrowed MongoDB client. Persist a staging intent
  with a unique, immutable object ID before the first remote chunk is written.
  Stream to that ID, recording verified size and SHA-256 when complete. Do not
  copy or re-upload bytes during publish. An object is public to PocketFiles
  readers only once active metadata points to it; downloaded content is always
  resolved by object ID, not filename.
- Upload **before** the metadata transaction. Today `FileSaveService` may call
  the filesystem publish operation inside the metadata transaction. Do not move
  long GridFS writes into that callback or hold Mongo metadata's shared
  write-fence for the upload. In the short metadata transaction select the
  deduplication winner and commit one usage; reuse the already-uploaded object
  by reference if it won. A losing attempt may clean up only its own object
  after the result is known. Concurrent duplicate uploads can temporarily
  transfer and store extra bytes, but one committed object should remain.
- Bind a content namespace to the intended metadata installation before
  enabling recovery. Multiple workers for that installation must use the same
  bucket. Separate SQLite databases must not share an unmanaged namespace,
  since each only knows its own references. Fail closed on namespace mismatch.

## 3. Recover without relying on a cross-store transaction

GridFS publication and metadata commit are independently acknowledged, even
with the same MongoDB cluster. Do not assume a lost response means rollback.
Persist enough intent to reconcile by usage ID and exact candidate object key.
If metadata confirms the candidate is referenced, keep it. If it confirms that
this attempt rolled back or chose another object, cleanup can retry by ID.
If the outcome cannot be established, retain the object and the intent.

Partial uploads may leave chunks without a completed file record. Keep their IDs
in the recovery journal and explicitly test cleanup of both chunks and file
records. Recovery must not race a live uploader: require an exclusive cleanup
claim and a tested way to fence stale publishers before claiming multi-process
support. A simple age-based TTL is not proof that an upload is safe to remove.
For purge, preserve the existing `PURGING` claim before deleting bytes and only
finalize metadata after idempotent cleanup. Confirm behavior for active download
streams racing purge; do not promise snapshot reads without a specific guard.

## Acceptance checks

1. Shared contract: stream round trip and SHA-256, zero bytes, exact limit and
   limit + 1, missing object, repeated cleanup; filesystem paths still work.
2. Run against an isolated real MongoDB. Save two identical files
   concurrently: two usages, one retained object. Cover both SQLite metadata +
   MongoDB content and MongoDB metadata + MongoDB content.
3. Interrupt mid-upload, after upload before metadata commit, after commit
   before its acknowledgement, and mid-purge. Assert no committed reference
   loses bytes and abandoned uploads can be reclaimed safely. Test two JVMs
   using one namespace before advertising multi-instance support; a wrong
   namespace must not trigger cleanup.
4. Send and verify a synthetic 3 GiB stream with bounded heap and measure
   latency, memory and DB traffic for representative small and large files.
   Only then decide if a separate small-file fast path is worthwhile.

**First implementation slice:** stream-based open and opaque storage handles,
with filesystem compatibility tests; no MongoDB content writes in that slice.
