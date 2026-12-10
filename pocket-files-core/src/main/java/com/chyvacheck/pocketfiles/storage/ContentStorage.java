/**
 * @file ContentStorage.java
 * @module pocket-files-core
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
 */
public interface ContentStorage {
	void initialize() throws IOException;

	void recover(MetadataStore metadataStore) throws IOException;

	StagedFile stage(InputStream input, String originalName) throws IOException;

	StoredFile plan(StagedFile staged, LocalDateTime dateTime);

	/** Persists the intent before content is published and keeps it locked until released. */
	SaveIntent record(UUID usageId, StagedFile staged, StoredFile candidate) throws IOException;

	void publish(StagedFile staged, StoredFile candidate) throws IOException;

	void deleteIfExists(StagedFile staged) throws IOException;

	void deleteIfExists(StoredFile stored) throws IOException;

	Path resolve(String relativePath);

	Path requireExisting(String relativePath) throws IOException;

	void requireReusable(StoredFile stored) throws IOException;

	interface SaveIntent extends AutoCloseable {
		/** Removes the reconciled receipt and releases the lock. */
		void finish() throws IOException;

		/** Releases the lock without removing a receipt that still needs reconciliation. */
		@Override
		void close() throws IOException;
	}
}
