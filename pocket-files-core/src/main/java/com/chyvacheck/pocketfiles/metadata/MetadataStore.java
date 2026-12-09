package com.chyvacheck.pocketfiles.metadata;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Backend SPI for PocketFiles metadata. No JDBC connection, SQL statement or
 * storage-specific object crosses this boundary. SQLException is retained as
 * the checked error type of the existing PocketFiles API.
 */
public interface MetadataStore {

	/** Prepares this store after the local file directories have been initialized. */
	void initialize() throws SQLException;

	/** Runs one read operation with a managed metadata session. */
	<T> T read(ReadWork<T> work) throws IOException, SQLException;

	/**
	 * Runs work in one transaction. Commit exactly once on success; roll back
	 * on failure. Do not retry the callback: it may also perform file I/O.
	 */
	<T> T inTransaction(WriteWork<T> work) throws SQLException;

	@FunctionalInterface
	interface ReadWork<T> {
		T execute(MetadataSession session) throws IOException, SQLException;
	}

	@FunctionalInterface
	interface WriteWork<T> {
		T execute(MetadataSession session) throws Exception;
	}
}
