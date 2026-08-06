# ADR-002: Configurable SHA-256 Storage Layout

- **Status:** Accepted
- **Date:** 2026-08-05
- **Conceptual storage layout version:** 2
- **Last updated:** 2026-08-06
- **Default SHA-256 segment profile:** `2 + 1`
- **Applies to:** newly created physical files
- **Related component:** PocketFiles

## 1. Context

The original PocketFiles storage layout distributed physical files by the date and time of upload.

A date-based layout is predictable and easy to inspect, but it does not self-balance under uneven load. A large number of files uploaded during the same day or hour can be placed in the same directory tree, while other directories remain almost empty.

PocketFiles therefore needs a storage layout that:

- does not depend on upload date or time;
- distributes files consistently regardless of upload intensity;
- remains deterministic for the same file content;
- works with deduplication;
- keeps the physical file UUID as the stable file identifier;
- supports future migration from the date-based layout;
- remains configurable for installations with different expected scales.

SHA-256 is already calculated during file staging and is already used for content deduplication. It is therefore also suitable as the source for directory distribution.

---

## 2. Decision

PocketFiles will support a SHA-256-based physical file storage layout.

The standard SHA-256 layout uses two directory segments:

```text
2 + 1
```

The first segment contains the first two hexadecimal characters of the
SHA-256 hash. The second segment contains the next one hexadecimal character.

For a SHA-256 value beginning with:

```text
ab4f7c...
```

the directory path is:

```text
ab/4/
```

The stored `relativePath` format is:

```text
{first 2 SHA-256 characters}/{third SHA-256 character}/{physicalFileUuid}.{extension}
```

Example:

```text
ab/4/550e8400-e29b-41d4-a716-446655440000.pdf
```

For a file without an extension:

```text
ab/4/550e8400-e29b-41d4-a716-446655440000
```

The complete path on local storage is:

```text
{baseDirectory}/files/{relativePath}
```

Example:

```text
/var/lib/pocket-files/files/ab/4/550e8400-e29b-41d4-a716-446655440000.pdf
```

The `files/` prefix is not stored inside `relativePath`. It is provided by the
configured physical files directory.

---

## 3. Storage layout version

The existing date-based layout is treated conceptually as:

```text
Storage layout version 1
```

The SHA-256-based layout defined by this ADR is treated conceptually as:

```text
Storage layout version 2
```

These version numbers identify architectural layout families. PocketFiles does
not currently persist or validate a runtime storage-layout version marker.

Version 2 identifies the SHA-256-based layout family.

The default version 2 segment profile is:

```text
[2, 1]
```

PocketFiles allows other segment profiles through configuration, but `[2, 1]`
is the standard profile and should be used unless an installation has a
documented capacity reason to use another layout.

A separate `storage_layout_version` database column or filesystem marker is
not required for the current implementation because:

- every physical file already stores its exact immutable `relativePath`;
- open, purge and delete operations use the stored `relativePath`;
- existing files do not need to be reinterpreted using the current configuration;
- migration can operate from the stored source path and explicitly write the new target path.

An explicit persisted layout version may be introduced later if migration
tooling, auditing, incompatible storage formats or layout-specific runtime
behavior requires it.

---

## 4. Why the default profile is `2 + 1`

A hexadecimal character has 16 possible values.

The `2 + 1` layout creates:

```text
16² × 16¹ = 4,096
```

possible leaf directories.

The structure contains:

- 256 first-level directories;
- 16 second-level directories inside each first-level directory;
- 4,096 leaf directories in total.

Expected average file distribution:

| Total physical files | Expected average files per leaf directory |
|---:|---:|
| 100,000 | about 24 |
| 1,000,000 | about 244 |
| 10,000,000 | about 2,441 |
| 100,000,000 | about 24,414 |
| 1,000,000,000 | about 244,141 |

The distribution is probabilistic, so there is no strict mathematical maximum for one directory. SHA-256 is expected to distribute values uniformly, and the average is calculated as:

```text
total physical files / 4,096
```

The operational design target for the default `2 + 1` profile is up to approximately 100 million physical files.

At that scale:

- the expected average is about 24,414 files per leaf directory;
- capacity planning should assume approximately 30,000 files per leaf directory;
- the number of directories remains manageable;
- the layout avoids excessive creation of mostly empty directories.

A `2 + 2` profile would create:

```text
16² × 16² = 65,536
```

leaf directories, which is 16 times more than `2 + 1`.

For the expected PocketFiles scale, `2 + 2` would produce a much sparser directory tree and more filesystem metadata overhead without a necessary operational benefit.

A deployment approaching hundreds of millions or billions of physical files should review the profile and may migrate to `2 + 2` or a deeper layout.

---

## 5. SHA-256 rules

The full SHA-256 value remains the content hash used for deduplication.

Only the configured leading characters are used for directory distribution.

For the default profile `[2, 1]`:

```text
SHA-256:  ab4f7c...
Segment 1: ab
Segment 2: 4
```

The following rules apply:

1. The SHA-256 value must not be `null`.
2. The SHA-256 value must contain exactly 64 characters.
3. Every character must be hexadecimal:
   - `0-9`
   - `a-f`
   - `A-F`
4. The value is normalized to lowercase before path generation.
5. Directory segment extraction is performed from left to right.
6. Segment boundaries must not exceed the 64-character SHA-256 length.
7. An invalid SHA-256 value causes the storage operation to fail.
8. PocketFiles must not fall back to a date-based, UUID-based or random directory when SHA-256 is missing or invalid.

Examples:

```text
AB4F... -> ab/4/
ab4f... -> ab/4/
```

Invalid examples:

```text
null
""
"ab4f"
64 characters containing "z"
a value longer than 64 characters
```

Failure must happen before the file is moved to its final physical location.

---

## 6. Physical file name format

The physical file name is based on the physical file UUID.

With an extension:

```text
{physicalFileUuid}.{extension}
```

Without an extension:

```text
{physicalFileUuid}
```

Examples:

```text
550e8400-e29b-41d4-a716-446655440000.pdf
550e8400-e29b-41d4-a716-446655440000
```

The UUID must use its canonical lowercase textual representation:

```text
xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
```

The physical file UUID remains the stable identifier of the physical file.

The SHA-256 value is not used as the file name because:

- SHA-256 identifies content, while UUID identifies the physical file record;
- UUID keeps the physical file identity independent from directory layout;
- deduplication can reuse an existing physical file record without renaming it;
- changing the storage layout does not change the physical file identifier;
- metadata, diagnostics and administrative operations can continue to address the physical file by UUID.

---

## 7. Extension normalization

The extension is derived from the original file name before the final physical file name is generated.

The normalized extension must follow these rules:

1. `null` means that the file has no extension.
2. Leading and trailing whitespace is removed.
3. A leading dot is removed.
4. The extension is converted to lowercase using a locale-independent conversion.
5. An empty value after normalization is treated as no extension.
6. Path separators are not allowed:
   - `/`
   - `\`
7. Whitespace is not allowed inside the normalized extension.
8. Additional dots are not allowed inside the normalized extension.
9. Allowed normalized characters are:
   - `a-z`
   - `0-9`
10. An invalid extension must be rejected rather than inserted into a path.

Examples:

```text
"PNG"   -> "png"
".PDF"  -> "pdf"
" jpg " -> "jpg"
null    -> no extension
""      -> no extension
"."     -> no extension
```

For an original name with multiple dots, only the final suffix is treated as the extension:

```text
archive.tar.gz -> gz
```

No trailing dot is added when the file has no extension.

---

## 8. Configurability

The SHA-256 layout is configured through a segment-length list.

Standard configuration:

```java
Sha256FilePathLayout.standard()
```

The standard factory is equivalent to:

```java
Sha256FilePathLayout.at(2, 1)
```

Equivalent conceptual value:

```text
[2, 1]
```

Each segment length must:

- be present;
- be greater than zero;
- not exceed the configured per-segment limit;
- keep the total used hash length at or below 64 characters.

The segment list must not be empty.

The layout configuration must be immutable after creation.

The standard profile remains `[2, 1]`, even though the implementation supports
other valid profiles.

Examples of supported alternative profiles:

```text
[2, 2]
[2, 2, 1]
[1, 1]
```

Alternative profiles must be treated as explicit deployment decisions and
documented before use.

---

## 9. Deduplication behavior

Deduplication uses the complete SHA-256 value, not the directory segments.

Directory segments are only a distribution mechanism.

When a file with the same SHA-256 value already exists:

1. PocketFiles reuses the existing physical file record.
2. The existing physical file UUID remains unchanged.
3. The existing `relativePath` remains unchanged.
4. A new physical copy is not created.
5. A new file usage may reference the existing physical file.
6. The current storage layout configuration must not recalculate or replace the path of the existing physical file.

This allows physical files created under storage layout version 1 and version 2 to coexist.

Changing the configured layout only affects newly created physical files.

---

## 10. Purge and orphan cleanup behavior

Purge must use the `relativePath` stored in physical file metadata.

Purge must not reconstruct the path from:

- the current storage configuration;
- the physical file creation date;
- the SHA-256 value;
- the currently selected segment profile.

This is required because the configuration may have changed after the physical file was created.

The same rule applies to background orphan cleanup.

For every orphaned physical file, cleanup must:

1. read the stored physical file metadata;
2. resolve the stored `relativePath` against the physical files directory;
3. delete the physical file;
4. update or remove metadata according to the cleanup transaction;
5. tolerate already missing files according to the defined purge policy.

Empty hash directories may remain after purge. Removing empty directories is optional and must not be required for correctness.

---

## 11. Migration behavior

Changing the active storage layout must not automatically move existing files.

The following rules apply:

1. Existing date-based files remain at their current paths.
2. Existing SHA-256-based files remain at their current paths.
3. A configuration change affects only newly created physical files.
4. Existing metadata continues to use the stored `relativePath`.
5. Automatic migration during application startup is not allowed.
6. Migration must be an explicit administrative operation.

A future migration from layout version 1 to version 2 should:

1. read the physical file metadata;
2. locate the source file using the stored `relativePath`;
3. verify or recalculate its SHA-256 value;
4. generate the version 2 target path using the selected segment profile;
5. create the required target directories;
6. move or copy the file to the target path;
7. verify that the target file exists and matches the expected SHA-256;
8. update `relativePath` in metadata;
9. remove the old physical file only after the metadata update is safe;
10. record migration failures for retry.

Migration must preserve:

- physical file ID;
- physical file UUID;
- SHA-256 value;
- file usages;
- deduplication relationships;
- file status;
- creation timestamps.

The physical file UUID must not change during migration.

---

## 12. Compatibility with date-based storage

Date-based storage remains supported for backward compatibility and explicit
deployment configuration.

Starting with PocketFiles `0.2.0`, the standard SHA-256 `2 + 1` layout is used
by default when a new `PocketFilesConfig` does not specify `filePathLayout`.

The compatibility rules are:

- existing configurations that explicitly select a date-based layout continue to work;
- deprecated date-depth configuration may map to the date-based layout;
- existing date-based files remain accessible through their stored `relativePath`;
- changing the default affects only newly created physical files;
- no existing file is moved merely because the library version changes;
- date-based and SHA-256-based files may coexist in one storage.

The SHA-256 default is equivalent to:

```java
Sha256FilePathLayout.standard()
```

A date-based layout can still be selected explicitly:

```java
DateFilePathLayout.at(DirectoryDepth.DAY)
```

Conceptual mapping:

```text
DateFilePathLayout   -> storage layout version 1
Sha256FilePathLayout -> storage layout version 2
```

---

## 13. Error handling

Path generation must reject invalid required data.

Expected behavior:

| Condition | Result |
|---|---|
| Physical file UUID is `null` | Fail immediately |
| SHA-256 is `null` | Fail immediately |
| SHA-256 is empty | Fail immediately |
| SHA-256 has fewer than 64 characters | Fail immediately |
| SHA-256 has more than 64 characters | Fail immediately |
| SHA-256 contains non-hexadecimal characters | Fail immediately |
| Extension is `null` | Store without extension |
| Extension becomes empty after normalization | Store without extension |
| Extension contains path separators | Reject extension |
| Extension contains unsupported characters | Reject extension |

No invalid value may be silently replaced with a fallback path.

---

## 14. Examples

### 14.1 Standard file

Input:

```text
SHA-256: ab4f7c93e7a52bdf98e753e174f8c497f214668323016b8c63e4091d6e2bc345
UUID:    550e8400-e29b-41d4-a716-446655440000
Extension: pdf
Segments: [2, 1]
```

Stored `relativePath`:

```text
ab/4/550e8400-e29b-41d4-a716-446655440000.pdf
```

### 14.2 File without extension

Input:

```text
SHA-256: 185f8db32271fe25f561a6fc938b2e264306ec304eda518007d1764826381969
UUID:    550e8400-e29b-41d4-a716-446655440000
Extension: null
Segments: [2, 1]
```

Stored `relativePath`:

```text
18/5/550e8400-e29b-41d4-a716-446655440000
```

### 14.3 Uppercase SHA-256 input

Input:

```text
SHA-256: AB4F7C93E7A52BDF98E753E174F8C497F214668323016B8C63E4091D6E2BC345
```

Normalized directory path:

```text
ab/4/
```

### 14.4 Alternative profile

Input:

```text
SHA-256: ab4f7c...
Segments: [2, 2]
```

Directory path:

```text
ab/4f/
```

This profile is supported but is not the PocketFiles standard profile.

---

## 15. Consequences

### Positive consequences

- Distribution no longer depends on upload time.
- Bursty uploads are spread across hash directories.
- The layout uses data already calculated during staging.
- The same layout works for small and large batches.
- Deduplication behavior remains unchanged.
- Physical file UUID remains the stable identity.
- Existing files remain accessible after configuration changes.
- The strategy can be reused by local storage and adapted for object-storage keys.
- Alternative segment profiles remain possible.

### Negative consequences

- The directory tree is less human-readable than a date-based structure.
- Operators cannot infer upload time from the path.
- A future profile change requires explicit migration if old files must be reorganized.
- SHA-256 must be available before the final path is generated.
- Multiple storage layouts may coexist in one installation.
- `2 + 1` may become too dense at very large scales approaching billions of files.

---

## 16. Rejected alternatives

### 16.1 Date-based directories

Example:

```text
2026/08/05/12/{uuid}.pdf
```

Rejected as the standard scalable layout because file distribution depends on upload time and burst intensity.

### 16.2 UUID-based directory segments

Example:

```text
55/0e/{uuid}.pdf
```

Rejected because SHA-256 is already available, represents content distribution and directly aligns with deduplication.

UUID remains the physical file name and stable identifier.

### 16.3 Full SHA-256 as file name

Example:

```text
ab/4/{fullSha256}.pdf
```

Rejected because it couples physical identity to content identity and makes the physical file UUID less useful.

### 16.4 Default `2 + 2`

Example:

```text
ab/4f/{uuid}.pdf
```

Rejected as the default profile because it creates 65,536 leaf directories, which is unnecessarily sparse for the expected PocketFiles scale.

It remains a supported alternative for larger installations.

### 16.5 Automatic fallback when SHA-256 is invalid

Rejected because fallback paths would hide data-integrity problems and create files under an unexpected layout.

---

## 17. Acceptance criteria mapping

| Acceptance criterion | Decision |
|---|---|
| Final path format is accepted | `ab/4/{physicalFileUuid}.{extension}` for the standard `[2, 1]` profile |
| Structure does not depend on upload date or time | Directories are derived only from SHA-256 |
| Distribution is based on content SHA-256 | Leading normalized hash characters form directory segments |
| Choice of `2 + 1` is explained | 4,096 leaf directories balance distribution and directory overhead |
| Expected files per directory are defined | About 24,414 average and 30,000 planned at 100 million physical files |
| Physical file UUID remains stable | UUID remains the physical file record identifier and file name |
| Format is documented | Defined in this ADR |
| Deduplication is considered | Existing physical file and existing path are reused |
| Purge is considered | Purge uses stored `relativePath` and never recalculates it |
| Migration is considered | Migration is explicit, preserves UUID and updates `relativePath` safely |
| Conceptual storage layout version is defined | SHA-256 storage layout family is version 2; no runtime marker is persisted yet |
| Missing or invalid SHA-256 behavior is defined | Operation fails without fallback |

---

## 18. Final decision summary

PocketFiles storage layout version 2 uses SHA-256-based directory distribution.

The standard configuration is:

```java
Sha256FilePathLayout.standard()
```

It is equivalent to:

```java
Sha256FilePathLayout.at(2, 1)
```

Starting with PocketFiles `0.2.0`, this standard SHA-256 layout is the default
for newly created physical files.

The stored path format is:

```text
{first 2 SHA-256 characters}/{third SHA-256 character}/{physicalFileUuid}.{normalizedExtension}
```

Example:

```text
ab/4/550e8400-e29b-41d4-a716-446655440000.pdf
```

The absolute local-storage path is:

```text
{baseDirectory}/files/ab/4/550e8400-e29b-41d4-a716-446655440000.pdf
```

SHA-256 is normalized to lowercase and must contain exactly 64 hexadecimal
characters.

The physical file UUID remains stable.

Files without an extension are stored without a trailing dot.

Deduplication reuses the existing physical file and its stored path.

Open, delete, restore, purge and orphan cleanup use the stored `relativePath`.

Existing files are never moved automatically.

Date-based storage remains available through explicit configuration.

The default `2 + 1` profile is intended for installations with up to
approximately 100 million physical files. Larger deployments should review
`2 + 2` or a deeper profile.
