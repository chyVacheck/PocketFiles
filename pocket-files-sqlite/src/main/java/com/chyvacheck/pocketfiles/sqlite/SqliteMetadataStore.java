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
import com.chyvacheck.pocketfiles.storage.StorageDirectories;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** SQLite metadata backend using the existing database file and schema. */
public final class SqliteMetadataStore implements MetadataStore {

	private final DatabaseConnectionFactory connections;
	private final MetadataTransactionManager transactions;
	private final PhysicalFileRepository physical = new PhysicalFileRepository();
	private final FileUsageRepository usage = new FileUsageRepository();

	/** Uses the SQLite database in the supplied PocketFiles configuration. */
	public SqliteMetadataStore(PocketFilesConfig config) {
		this(new DatabaseConnectionFactory(new StorageDirectories(config)));
	}

	/** Uses a supplied SQLite connection factory. */
	public SqliteMetadataStore(DatabaseConnectionFactory connections) {
		this.connections = Objects.requireNonNull(connections, "connections must not be null");
		this.transactions = new MetadataTransactionManager(connections);
	}

	@Override
	public void initialize() throws MetadataException {
		sql("Initialize SQLite metadata", () -> {
			new MetadataSchemaInitializer(this.connections).initialize();
			return null;
		});
	}

	@Override
	public boolean wasSaveCommitted(UUID usageId) throws IOException, MetadataException {
		// SQLite resolves a transaction before returning control to the caller
		// or releasing the process's locks. Usage records survive delete/purge.
		return this.read(session -> session.findUsageByUuid(usageId).isPresent());
	}

	@Override
	public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
		try (Connection connection = this.connections.createConnection()) {
			return work.execute(new Session(connection));
		} catch (SQLException failure) {
			throw new MetadataException("Read SQLite metadata failed", failure);
		}
	}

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
				for (var suppressed : failure.getSuppressed()) metadata.addSuppressed(suppressed);
				throw metadata;
			}
			var metadata = new MetadataException("Transaction failed", original);
			for (var suppressed : failure.getSuppressed()) metadata.addSuppressed(suppressed);
			throw metadata;
		} catch (SQLException failure) {
			throw new MetadataException("SQLite metadata transaction failed", failure);
		}
	}

	private static <T> T sql(String operation, SqlWork<T> work) throws MetadataException {
		try {
			return work.execute();
		} catch (SQLException failure) {
			throw new MetadataException(operation + " failed", failure);
		}
	}

	@FunctionalInterface
	private interface SqlWork<T> {
		T execute() throws SQLException;
	}

	private static final class CallbackFailure extends SQLException {

		private static final long serialVersionUID = 1L;

		private CallbackFailure(Exception cause) {
			super(cause);
		}
	}

	private final class Session implements MetadataSession {

		private final Connection connection;

		private Session(Connection connection) {
			this.connection = connection;
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) throws MetadataException {
			return sql("SQLite findBySha256AndSizeBytes", () -> physical.findBySha256AndSizeBytes(this.connection, sha256, sizeBytes));
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) throws MetadataException {
			return sql("SQLite findById", () -> physical.findById(this.connection, id));
		}

		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws MetadataException {
			return sql("SQLite insert", () -> physical.insert(this.connection, metadata));
		}

		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException {
			return sql("SQLite markActive", () -> physical.markActive(this.connection, id, at));
		}

		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException {
			return sql("SQLite markOrphaned", () -> physical.markOrphaned(this.connection, id, at));
		}

		@Override
		public PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException {
			return sql("SQLite claimPhysicalPurge", () -> physical.claimPurge(this.connection, id, at));
		}

		@Override
		public PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException {
			return sql("SQLite finishPhysicalPurge", () -> physical.finishPurge(this.connection, id, at));
		}

		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws MetadataException {
			return sql("SQLite findByUuid", () -> usage.findByUuid(this.connection, uuid));
		}

		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws MetadataException {
			return sql("SQLite insert", () -> usage.insert(this.connection, metadata));
		}

		@Override
		public FileUsageMetadata markUsageActive(long id) throws MetadataException {
			return sql("SQLite markActive", () -> usage.markActive(this.connection, id));
		}

		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException {
			return sql("SQLite markDeleted", () -> usage.markDeleted(this.connection, id, at));
		}

		@Override
		public long countActiveUsages(long physicalFileId) throws MetadataException {
			return sql("SQLite countActiveByPhysicalFileId", () -> usage.countActiveByPhysicalFileId(this.connection, physicalFileId));
		}
	}
}
