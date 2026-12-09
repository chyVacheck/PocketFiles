package com.chyvacheck.pocketfiles.sqlite;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.DatabaseConnectionFactory;
import com.chyvacheck.pocketfiles.metadata.MetadataSchemaInitializer;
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
	public void initialize() throws SQLException {
		new MetadataSchemaInitializer(this.connections).initialize();
	}

	@Override
	public <T> T read(ReadWork<T> work) throws IOException, SQLException {
		try (Connection connection = this.connections.createConnection()) {
			return work.execute(new Session(connection));
		}
	}

	@Override
	public <T> T inTransaction(WriteWork<T> work) throws SQLException {
		return this.transactions.execute(connection -> work.execute(new Session(connection)));
	}

	private final class Session implements MetadataSession {

		private final Connection connection;

		private Session(Connection connection) {
			this.connection = connection;
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) throws SQLException {
			return physical.findBySha256AndSizeBytes(this.connection, sha256, sizeBytes);
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) throws SQLException {
			return physical.findById(this.connection, id);
		}

		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws SQLException {
			return physical.insert(this.connection, metadata);
		}

		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) throws SQLException {
			return physical.markActive(this.connection, id, at);
		}

		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws SQLException {
			return physical.markOrphaned(this.connection, id, at);
		}

		@Override
		public PhysicalFileMetadata markPhysicalDeleted(long id, long at) throws SQLException {
			return physical.markDeleted(this.connection, id, at);
		}

		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws SQLException {
			return usage.findByUuid(this.connection, uuid);
		}

		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws SQLException {
			return usage.insert(this.connection, metadata);
		}

		@Override
		public FileUsageMetadata markUsageActive(long id) throws SQLException {
			return usage.markActive(this.connection, id);
		}

		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) throws SQLException {
			return usage.markDeleted(this.connection, id, at);
		}

		@Override
		public long countActiveUsages(long physicalFileId) throws SQLException {
			return usage.countActiveByPhysicalFileId(this.connection, physicalFileId);
		}
	}
}
