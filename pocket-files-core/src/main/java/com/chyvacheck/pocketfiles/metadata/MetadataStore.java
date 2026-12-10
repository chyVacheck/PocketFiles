package com.chyvacheck.pocketfiles.metadata;

import java.io.IOException;
import java.util.UUID;

/**
 * Backend SPI for PocketFiles metadata. Storage-specific objects and exceptions
 * do not cross this boundary as API types.
 */
public interface MetadataStore {

	/** Prepares this store after the local file directories have been initialized. */
	void initialize() throws MetadataException;

	/**
	 * Resolves a failed or interrupted save by its reserved usage UUID.
	 * Return false only if the previous transaction can no longer commit.
	 * A backend without authoritative readback must decline recovery.
	 */
	default boolean wasSaveCommitted(UUID usageId) throws IOException, MetadataException {
		throw new MetadataException("This metadata store does not support authoritative save recovery");
	}

	/** Runs one read operation with a managed metadata session. */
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

	@FunctionalInterface
	interface IoWriteWork<T> {
		T execute(MetadataSession session) throws IOException, MetadataException;
	}

	@FunctionalInterface
	interface ReadWork<T> {
		T execute(MetadataSession session) throws IOException, MetadataException;
	}

	@FunctionalInterface
	interface WriteWork<T> {
		T execute(MetadataSession session) throws MetadataException;
	}
}
