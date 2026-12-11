/**
 * @file ContentStorage.java
 * @module pocket-files-core
 * @description Contract for staging, publishing and recovering file content.
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

import com.chyvacheck.pocketfiles.metadata.MetadataStore;

/**
 * Staging, publication and crash recovery for PocketFiles content.
 * The current facade returns local paths; this contract is not yet a remote object API.
 * Recovery checks publication receipts against {@link MetadataStore}.
 *
 * @see SaveIntent
 */
public interface ContentStorage {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates or verifies the content namespace before staging or recovering files.
	 */
	void initialize() throws IOException;

	/**
	 * Reconciles interrupted file writes with authoritative metadata before serving new operations.
	 */
	void recover(MetadataStore metadataStore) throws IOException;

	/**
	 * Writes the upload to temporary storage and returns its size and checksum before publication.
	 */
	StagedFile stage(InputStream input, String originalName) throws IOException;

	/**
	 * Chooses the final content location without publishing or writing the bytes.
	 */
	StoredFile plan(StagedFile staged, LocalDateTime dateTime);

	/**
	 * Persists the intent before content is published and keeps it locked until released.
	 */
	SaveIntent record(UUID usageId, StagedFile staged, StoredFile candidate) throws IOException;

	/**
	 * Makes the staged bytes available at the candidate location without replacing an existing object.
	 */
	void publish(StagedFile staged, StoredFile candidate) throws IOException;

	/**
	 * Removes the selected file if present; a missing file is already a successful cleanup.
	 */
	void deleteIfExists(StagedFile staged) throws IOException;

	/**
	 * Removes the selected file if present; a missing file is already a successful cleanup.
	 */
	void deleteIfExists(StoredFile stored) throws IOException;

	/**
	 * Resolves a storage-relative location without requiring the file to exist.
	 */
	Path resolve(String relativePath);

	/**
	 * Resolves the recorded location and fails if usable content is missing.
	 */
	Path requireExisting(String relativePath) throws IOException;

	/**
	 * Checks that existing content is safe to reuse instead of writing another copy.
	 */
	void requireReusable(StoredFile stored) throws IOException;

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * A durable receipt with a separate lifetime for the recovery lock.
	 */
	interface SaveIntent extends AutoCloseable {

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Removes the reconciled receipt and releases the lock.
		 */
		void finish() throws IOException;

		/**
		 * Releases the lock without removing a receipt that still needs reconciliation.
		 */
		@Override
		void close() throws IOException;
	}
}
