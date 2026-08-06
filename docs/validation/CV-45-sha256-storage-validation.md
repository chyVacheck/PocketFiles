# CV-45: SHA-256 Storage Validation

- **Status:** Passed
- **Date:** 2026-08-06
- **Issue:** CV-45
- **Module:** `pocket-files-core`
- **Layout:** `Sha256FilePathLayout.standard()` (`2 + 1`)

## Scope

The validation covered:

- SHA-256 directory distribution;
- independence from upload time;
- save and open operations;
- deduplication;
- delete, restore and purge;
- staged-file cleanup after failures;
- persisted `relativePath`;
- compatibility with the existing core test suite.

## Results

### Directory space

The path strategy was tested against all `4,096` possible three-character
hexadecimal prefixes used by the standard `2 + 1` layout.

- Expected unique leaf directories: `4,096`
- Actual unique leaf directories: `4,096`
- Unexpected collisions: `0`

### Integration distribution

The public `PocketFiles` facade saved `256` files with unique content using the
same fixed clock.

- Physical files saved: `256`
- Hash directories used: `249`
- Maximum files in one leaf directory: `2`
- Incorrect `relativePath` values: `0`
- Files remaining in `.tmp`: `0`

The result confirms that directory selection follows the SHA-256 prefix rather
than upload time.

### Deduplication and lifecycle

Saving identical content twice created two file usages and reused one physical
file.

The complete lifecycle passed:

```text
save
→ open
→ delete
→ restore
→ open
→ delete
→ purge
```

The stored `relativePath` remained unchanged until purge removed the physical
file.

### Failure cleanup

Validated failure scenarios did not leave staged or incomplete physical files:

- final storage failure removed the staged file;
- metadata persistence failure removed the already moved physical file;
- no temporary files remained after cleanup.

## Test command

```bash
./gradlew clean test
```

Result:

```text
BUILD SUCCESSFUL
```

## Conclusion

The standard SHA-256 `2 + 1` layout passed distribution, lifecycle,
deduplication and cleanup validation.

Existing date-based and SHA-256-based physical files remain compatible because
PocketFiles resolves lifecycle operations through the persisted
`relativePath`.
