/**
 * @file SqliteMetadataStore.java
 * @module pocket-files-sqlite
 * @description Implements backend-neutral metadata operations over SQLite.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.sqlite;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.DatabaseConnectionFactory;
import com.chyvacheck.pocketfiles.metadata.MetadataSchemaInitializer;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.repository.FileUsageRepository;
import com.chyvacheck.pocketfiles.metadata.repository.PhysicalFileRepository;
import com.chyvacheck.pocketfiles.metadata.transaction.MetadataTransactionManager;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite implementation of {@link MetadataStore}, using the existing database file and schema.
 */
public final class SqliteMetadataStore implements MetadataStore {

	/**
	 * ? === === === Fields === === ===
	 */

	private final DatabaseConnectionFactory connections;
	private final MetadataTransactionManager transactions;
	private final PhysicalFileRepository physical = new PhysicalFileRepository();
	private final FileUsageRepository usage = new FileUsageRepository();

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Uses the SQLite database in the supplied PocketFiles configuration.
	 */
	public SqliteMetadataStore(PocketFilesConfig config) {
		this(new DatabaseConnectionFactory(config.getBaseDirectory().resolve("metadata.db")));
	}

	/**
	 * Uses a supplied SQLite connection factory.
	 */
	public SqliteMetadataStore(DatabaseConnectionFactory connections) {
		this.connections = Objects.requireNonNull(connections, "connections must not be null");
		this.transactions = new MetadataTransactionManager(connections);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Initializes or upgrades the SQLite schema before metadata is accessed.
	 */
	@Override
	public void initialize() throws MetadataException {
		sql("Initialize SQLite metadata", () -> {
			new MetadataSchemaInitializer(this.connections).initialize();
			return null;
		});
	}

	/**
	 * Checks for a committed usage UUID through the adapter’s write-serialization boundary.
	 */
	@Override
	public boolean wasSaveCommitted(UUID usageId) throws IOException, MetadataException {
		// SQLite resolves a transaction before returning control to the caller
		// or releasing the process's locks. Usage records survive delete/purge.
		return this.read(session -> session.findUsageByUuid(usageId).isPresent());
	}

	/**
	 * Runs a metadata operation against a consistent read view.
	 */
	@Override
	public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
		try (Connection connection = this.connections.createConnection()) {
			return work.execute(new Session(connection));
		} catch (SQLException failure) {
			throw new MetadataException("Read SQLite metadata failed", failure);
		}
	}

	/**
	 * Runs a metadata write and commits its result or aborts on failure.
	 */
	@Override
	public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
		try {
			return this.transactions.execute(connection -> {
				try {
					return work.execute(new Session(connection));
				} catch (MetadataException | RuntimeException failure) {
					throw new CallbackFailure(failure);
				}
			});
		} catch (CallbackFailure failure) {
			var original = failure.getCause();
			if (original instanceof MetadataException metadata) {
				for (var suppressed : failure.getSuppressed())
					metadata.addSuppressed(suppressed);
				throw metadata;
			}
			var metadata = new MetadataException("Transaction failed", original);
			for (var suppressed : failure.getSuppressed())
				metadata.addSuppressed(suppressed);
			throw metadata;
		} catch (SQLException failure) {
			throw new MetadataException("SQLite metadata transaction failed", failure);
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Runs a JDBC call and translates SQL failures to the metadata exception contract.
	 */
	private static <T> T sql(String operation, SqlWork<T> work) throws MetadataException {
		try {
			return work.execute();
		} catch (SQLException failure) {
			throw new MetadataException(operation + " failed", failure);
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * A JDBC callback whose checked SQL failure is translated by the adapter.
	 */
	@FunctionalInterface
	private interface SqlWork<T> {

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Performs the JDBC operation and propagates the original SQL failure.
		 */
		T execute() throws SQLException;
	}

	/**
	 * Carries a callback failure across the JDBC transaction boundary.
	 */
	private static final class CallbackFailure extends SQLException {

		/**
		 * ? === === === Static Fields === === ===
		 */

		private static final long serialVersionUID = 1L;

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Preserves the callback failure until the transaction has been unwound.
		 */
		private CallbackFailure(Exception cause) {
			super(cause);
		}
	}

	/**
	 * Binds metadata operations to one backend session and its transaction context.
	 */
	private final class Session implements MetadataSession {

		/**
		 * ? === === === Fields === === ===
		 */

		private final Connection connection;

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Binds SQL statements to the supplied connection and its transaction.
		 */
		private Session(Connection connection) {
			this.connection = connection;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Finds the reusable physical record for a SHA-256 digest and byte length.
		 */
		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes)
				throws MetadataException {
			return sql(
					"SQLite findBySha256AndSizeBytes",
					() -> physical.findBySha256AndSizeBytes(this.connection, sha256, sizeBytes));
		}

		/**
		 * Looks up physical metadata by its internal ID, without opening the content.
		 */
		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) throws MetadataException {
			return sql("SQLite findById", () -> physical.findById(this.connection, id));
		}

		/**
		 * Inserts a physical metadata record and returns its assigned identity.
		 */
		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws MetadataException {
			return sql("SQLite insert", () -> physical.insert(this.connection, metadata));
		}

		/**
		 * Marks retained physical content active and clears the orphaned timestamp.
		 */
		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException {
			return sql("SQLite markActive", () -> physical.markActive(this.connection, id, at));
		}

		/**
		 * Marks physical content unreferenced while retaining its bytes for recovery or restore.
		 */
		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException {
			return sql("SQLite markOrphaned", () -> physical.markOrphaned(this.connection, id, at));
		}

		/**
		 * Claims a physical record before deleting its bytes so it cannot be reused concurrently.
		 */
		@Override
		public PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException {
			return sql("SQLite claimPhysicalPurge", () -> physical.claimPurge(this.connection, id, at));
		}

		/**
		 * Finalizes the physical record after the content deletion has completed.
		 */
		@Override
		public PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException {
			return sql("SQLite finishPhysicalPurge", () -> physical.finishPurge(this.connection, id, at));
		}

		/**
		 * Finds the usage record by its public UUID, including inactive records.
		 */
		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws MetadataException {
			return sql("SQLite findByUuid", () -> usage.findByUuid(this.connection, uuid));
		}

		/**
		 * Inserts a new usage pointing to existing physical metadata.
		 */
		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws MetadataException {
			return sql("SQLite insert", () -> usage.insert(this.connection, metadata));
		}

		/**
		 * Restores the usage to active state and clears its deletion timestamp.
		 */
		@Override
		public FileUsageMetadata markUsageActive(long id) throws MetadataException {
			return sql("SQLite markActive", () -> usage.markActive(this.connection, id));
		}

		/**
		 * Marks the logical usage deleted without deleting the physical bytes.
		 */
		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException {
			return sql("SQLite markDeleted", () -> usage.markDeleted(this.connection, id, at));
		}

		/**
		 * Counts active references to the physical record to support orphaning and purge decisions.
		 */
		@Override
		public long countActiveUsages(long physicalFileId) throws MetadataException {
			return sql(
					"SQLite countActiveByPhysicalFileId",
					() -> usage.countActiveByPhysicalFileId(this.connection, physicalFileId));
		}
	}
}
