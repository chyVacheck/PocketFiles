/**
 * @file MetadataTransactionManager.java
 * @module pocket-files-sqlite
 * @description Owns SQLite transaction setup, commit and rollback.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.transaction;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

import com.chyvacheck.pocketfiles.metadata.DatabaseConnectionFactory;

/**
 * Executes metadata operations inside JDBC transactions.
 *
 * <p>
 * Each execution obtains a new connection from the configured
 * {@link DatabaseConnectionFactory}, disables automatic commits, executes the
 * supplied callback and commits the transaction when the callback completes
 * successfully.
 *
 * <p>
 * When the callback fails, the transaction is rolled back. SQL exceptions are
 * rethrown directly, while other exceptions are wrapped in an
 * {@link SQLException}. The connection belongs exclusively to this transaction.
 */
public final class MetadataTransactionManager {

	/**
	 * ? === === === Fields === === ===
	 */

	private final DatabaseConnectionFactory databaseConnectionFactory;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a metadata transaction manager.
	 *
	 * @param databaseConnectionFactory the factory used to create database
	 *                                  connections
	 * @throws NullPointerException if {@code databaseConnectionFactory} is
	 *                              {@code null}
	 */
	public MetadataTransactionManager(
			DatabaseConnectionFactory databaseConnectionFactory) {

		this.databaseConnectionFactory = Objects.requireNonNull(
				databaseConnectionFactory,
				"databaseConnectionFactory must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Executes the supplied callback inside a database transaction.
	 *
	 * <p>
	 * The transaction is committed when the callback returns successfully. If
	 * the callback throws an exception, the transaction is rolled back.
	 *
	 * @param callback the operation to execute inside the transaction
	 * @param <T>      the type of result returned by the callback
	 * @return the result returned by the callback
	 * @throws NullPointerException if {@code callback} is {@code null}
	 * @throws SQLException         if a connection cannot be created, a transaction
	 *                              operation fails or the callback throws an
	 *                              exception
	 */
	public <T> T execute(TransactionCallback<T> callback) throws SQLException {
		Objects.requireNonNull(
				callback,
				"callback must not be null");

		try (Connection connection = this.databaseConnectionFactory.createConnection()) {

			connection.setAutoCommit(false);

			try {
				T result = callback.execute(connection);

				connection.commit();

				return result;
			} catch (Exception | Error failure) {
				try {
					connection.rollback();
				} catch (SQLException rollbackFailure) {
					failure.addSuppressed(rollbackFailure);
				}
				if (failure instanceof Error error)
					throw error;
				if (failure instanceof SQLException sqlException)
					throw sqlException;
				throw new SQLException("Transaction failed", failure);
			}
		}
	}
}
