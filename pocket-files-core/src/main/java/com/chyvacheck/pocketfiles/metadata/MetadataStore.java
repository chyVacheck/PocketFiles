/**
 * @file MetadataStore.java
 * @module pocket-files-core
 * @description Storage-independent contract for metadata reads and transactions.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.metadata;

import java.io.IOException;
import java.util.UUID;

/**
 * Backend SPI for PocketFiles metadata. Storage-specific objects and exceptions
 * do not cross this boundary as API types. A callback receives a {@link MetadataSession}
 * that is valid only for the duration of the callback.
 *
 * @see MetadataException
 */
public interface MetadataStore {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Prepares this store after the local file directories have been initialized.
	 */
	void initialize() throws MetadataException;

	/**
	 * Resolves a failed or interrupted save by its reserved usage UUID.
	 * Return false only if the previous transaction can no longer commit.
	 * A backend without authoritative readback must decline recovery.
	 */
	default boolean wasSaveCommitted(UUID usageId) throws IOException, MetadataException {
		throw new MetadataException("This metadata store does not support authoritative save recovery");
	}

	/**
	 * Runs one read operation with a managed metadata session.
	 */
	<T> T read(ReadWork<T> work) throws IOException, MetadataException;

	/**
	 * Runs work in one transaction. Commit exactly once on success; roll back
	 * on failure. Propagate a callback's MetadataException unchanged. Do not retry
	 * the callback: it may also perform file I/O. Concurrent writes to a physical
	 * file and its usages must be serialized or reject a stale snapshot before
	 * commit; a purge claim and reactivation must never both commit.
	 */
	<T> T inTransaction(WriteWork<T> work) throws MetadataException;

	/**
	 * Executes one write callback that can also perform file I/O. The adapter rolls
	 * back on either kind of checked failure. Keep the original file error for callers.
	 */
	default <T> T inTransactionWithIo(IoWriteWork<T> work) throws IOException, MetadataException {
		try {
			return this.inTransaction(session -> {
				try {
					return work.execute(session);
				} catch (IOException failure) {
					throw new MetadataException.CallbackIoFailure(failure);
				}
			});
		} catch (MetadataException.CallbackIoFailure failure) {
			var original = failure.original();
			for (var suppressed : failure.getSuppressed()) {
				original.addSuppressed(suppressed);
			}
			throw original;
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * A transactional metadata operation that may also report an I/O failure.
	 */
	@FunctionalInterface
	interface IoWriteWork<T> {

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Executes transactional metadata work that can fail with an I/O error.
		 */
		T execute(MetadataSession session) throws IOException, MetadataException;
	}

	/**
	 * A callback executed through a read-only view of the metadata store.
	 */
	@FunctionalInterface
	interface ReadWork<T> {

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Runs the requested metadata reads through the supplied session.
		 */
		T execute(MetadataSession session) throws IOException, MetadataException;
	}

	/**
	 * A metadata callback executed inside the adapter’s transaction.
	 */
	@FunctionalInterface
	interface WriteWork<T> {

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Executes the metadata changes that will be committed together.
		 */
		T execute(MetadataSession session) throws MetadataException;
	}
}
