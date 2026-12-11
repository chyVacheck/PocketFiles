/**
 * @file MongoMetadataStore.java
 * @module pocket-files-mongo
 * @description Replica-set metadata store for PocketFiles.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.mongo;

import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.COUNTER_VALUE;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.DELETED_AT;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.ID;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.PHYSICAL_FILE_ID;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.RELATIVE_PATH;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.SCHEMA_VERSION_KEY;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.SHA256;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.SIZE_BYTES;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.STATUS;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.STATUS_CHANGED_AT;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.UUID_KEY;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Indexes.ascending;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.setOnInsert;
import static com.mongodb.client.model.Updates.unset;

/**
 * ! java imports
 */
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * ! my imports
 */
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
/**
 * ! lib imports
 */
import com.mongodb.ClientSessionOptions;
import com.mongodb.MongoException;
import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.TransactionOptions;
import com.mongodb.WriteConcern;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.UpdateOptions;

/**
 * Optional implementation of {@link MetadataStore} for replica sets.
 * This adapter stores metadata, not content bytes, and does not own the
 * supplied Mongo client.
 */
public final class MongoMetadataStore implements MetadataStore {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Wire protocol version advertised by MongoDB 6.0.
	 */
	private static final int MIN_SUPPORTED_WIRE_VERSION = 17;

	private static final int SCHEMA_VERSION = 2;
	private static final String SCHEMA = "schema";
	private static final String FENCE = "write-fence";
	private static final String PHYSICAL = "physical_files";
	private static final String USAGES = "file_usages";
	private static final List<Integer> RESERVED = List.of(
			PhysicalFileStatus.ACTIVE.getCode(),
			PhysicalFileStatus.ORPHANED.getCode(),
			PhysicalFileStatus.PURGING.getCode());
	private static final TransactionOptions TX = TransactionOptions.builder()
			.readPreference(ReadPreference.primary()).readConcern(ReadConcern.SNAPSHOT)
			.writeConcern(WriteConcern.MAJORITY).build();

	/**
	 * ? === === === Fields === === ===
	 */

	private final MongoClient client;
	private final MongoDatabase database;
	private final MongoCollection<Document> physical;
	private final MongoCollection<Document> usages;
	private final MongoCollection<Document> counters;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * The database must be dedicated to one logical PocketFiles root.
	 */
	public MongoMetadataStore(
			MongoClient client,
			String databaseName) {

		this.client = Objects.requireNonNull(client, "client must not be null");
		this.database = client.getDatabase(Objects.requireNonNull(databaseName, "databaseName must not be null"))
				.withReadPreference(ReadPreference.primary()).withReadConcern(ReadConcern.MAJORITY)
				.withWriteConcern(WriteConcern.MAJORITY);

		this.physical = this.database.getCollection(PHYSICAL);
		this.usages = this.database.getCollection(USAGES);
		this.counters = this.database.getCollection("counters");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Checks replica-set capabilities, verifies schema version and creates metadata
	 * indexes.
	 */
	@Override
	public void initialize() throws MetadataException {
		try {
			this.requireSupportedReplicaSet();
			this.initializeSchema();
			this.initializeCounters();
			this.createMetadataIndexes();
		} catch (MongoException failure) {
			throw new MetadataException("Initialize MongoDB metadata failed", failure);
		}
	}

	/**
	 * Rejects unsupported servers before initialization writes any metadata.
	 *
	 * @throws MetadataException if the deployment does not support the required
	 *                           transactions
	 */
	private void requireSupportedReplicaSet() throws MetadataException {
		Document hello = this.database.runCommand(new Document("hello", 1));
		boolean isReplicaSet = hello.get("setName") instanceof String;
		boolean supportsSessions = hello.get("logicalSessionTimeoutMinutes") != null;

		if (!isReplicaSet
				|| !supportsSessions
				|| hello.getInteger("maxWireVersion", 0) < MIN_SUPPORTED_WIRE_VERSION) {
			throw new MetadataException("MongoDB metadata requires a MongoDB 6.0+ replica set");
		}
	}

	/**
	 * Creates the schema marker on first use and rejects a different stored
	 * version.
	 *
	 * @throws MetadataException if the stored schema version is unsupported
	 */
	private void initializeSchema() throws MetadataException {
		Bson bySchemaId = eq(ID, SCHEMA);
		this.counters.updateOne(
				bySchemaId,
				setOnInsert(SCHEMA_VERSION_KEY, SCHEMA_VERSION),
				new UpdateOptions().upsert(true));

		Document schema = this.counters.find(bySchemaId).first();
		boolean supportedVersion = schema != null
				&& Integer.valueOf(SCHEMA_VERSION).equals(schema.get(SCHEMA_VERSION_KEY));

		if (!supportedVersion) {
			throw new MetadataException("Unsupported MongoDB metadata schema version");
		}
	}

	/**
	 * Creates missing counters without resetting IDs or the existing write fence.
	 */
	private void initializeCounters() {
		for (String key : List.of(FENCE, PHYSICAL, USAGES)) {
			this.counters.updateOne(
					eq(ID, key),
					setOnInsert(COUNTER_VALUE, 0L),
					new UpdateOptions().upsert(true));
		}
	}

	/**
	 * Establishes identity, deduplication and active-usage lookup indexes.
	 */
	private void createMetadataIndexes() {
		this.physical.createIndex(
				ascending(UUID_KEY),
				new IndexOptions().unique(true));
		this.physical.createIndex(
				ascending(RELATIVE_PATH),
				new IndexOptions().unique(true));
		this.physical.createIndex(
				ascending(SHA256, SIZE_BYTES),
				new IndexOptions()
						.unique(true)
						.partialFilterExpression(in(STATUS, RESERVED)));
		this.usages.createIndex(
				ascending(UUID_KEY),
				new IndexOptions().unique(true));
		this.usages.createIndex(
				ascending(PHYSICAL_FILE_ID, STATUS));
	}

	/**
	 * Checks for a committed usage UUID through the adapter’s write-serialization
	 * boundary.
	 */
	@Override
	public boolean wasSaveCommitted(UUID usageId) throws MetadataException {
		// The same fence as every writer: an unresolved earlier save cannot
		// commit after this transaction has observed an absent usage.
		return this.inTransaction(session -> session.findUsageByUuid(usageId).isPresent());
	}

	/**
	 * Runs a metadata operation against a consistent read view.
	 */
	@Override
	public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
		try (ClientSession clientSession = this.client
				.startSession(ClientSessionOptions.builder().snapshot(true).build())) {
			return work.execute(new Session(clientSession, false));
		} catch (MongoException failure) {
			throw new MetadataException("Read MongoDB metadata failed", failure);
		}
	}

	/**
	 * Runs a metadata write and commits its result or aborts on failure.
	 */
	@Override
	public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
		try (ClientSession clientSession = this.client.startSession()) {
			this.claimFence(clientSession);
			T result;
			try {
				result = work.execute(new Session(clientSession, true));
			} catch (MetadataException | Error failure) {
				abort(clientSession, failure);
				throw failure;
			} catch (RuntimeException failure) {
				abort(clientSession, failure);
				throw new MetadataException("MongoDB metadata callback failed", failure);
			}

			for (int retry = 0;; retry++) {
				try {
					clientSession.commitTransaction();
					return result;
				} catch (MongoException failure) {
					if (retry < 2
							&& failure.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL)) {
						continue;
					}
					throw new MetadataException("Commit MongoDB metadata failed", failure);
				}
			}
		} catch (MongoException failure) {
			throw new MetadataException("MongoDB metadata transaction failed", failure);
		}
	}

	/**
	 * Acquires the metadata write fence before running user work; conflicts can be
	 * retried here.
	 */
	private void claimFence(ClientSession session) throws MetadataException {
		// Serialize metadata writers before calling any callback that can move bytes.
		// Retry only this acquisition, never the callback.
		for (int retry = 0;; retry++) {
			session.startTransaction(TX);
			try {
				if (this.counters.updateOne(session, eq(ID, FENCE), inc(COUNTER_VALUE, 1L)).getMatchedCount() != 1L) {
					throw new MetadataException("MongoDB metadata store is not initialized");
				}
				return;
			} catch (MongoException failure) {
				abort(session, failure);
				if (retry >= 9
						|| !failure.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL))
					throw failure;
				try {
					Thread.sleep(10L << Math.min(retry, 5));
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					throw new MetadataException("Interrupted waiting for MongoDB metadata writer", interrupted);
				}
			} catch (MetadataException failure) {
				abort(session, failure);
				throw failure;
			}
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Aborts the transaction without replacing the original failure if cleanup also
	 * fails.
	 */
	private static void abort(ClientSession session, Throwable cause) {
		try {
			if (session.hasActiveTransaction())
				session.abortTransaction();
		} catch (RuntimeException abortFailure) {
			cause.addSuppressed(abortFailure);
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Binds metadata operations to one backend session and its transaction context.
	 */
	private final class Session implements MetadataSession {

		/**
		 * ? === === === Fields === === ===
		 */

		private final ClientSession session;
		private final boolean writable;
		private final FindOneAndUpdateOptions after = new FindOneAndUpdateOptions()
				.returnDocument(ReturnDocument.AFTER);

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Binds operations to the MongoDB session and records whether writes are
		 * permitted.
		 */
		private Session(ClientSession session, boolean writable) {
			this.session = session;
			this.writable = writable;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Rejects mutations through a read-only metadata session.
		 */
		private void requireWrite() throws MetadataException {
			if (!this.writable)
				throw new MetadataException("Metadata read session cannot write");
		}

		/**
		 * Allocates the next numeric identity from the named collection counter.
		 */
		private long nextId(String collection) throws MetadataException {
			var counter = counters.findOneAndUpdate(
					this.session,
					eq(ID, collection),
					inc(COUNTER_VALUE, 1L),
					this.after);
			if (counter == null
					|| counter.getLong(COUNTER_VALUE) <= 0)
				throw new MetadataException("Invalid MongoDB metadata counter");
			return counter.getLong(COUNTER_VALUE);
		}

		/**
		 * Finds the reusable physical record for a SHA-256 digest and byte length.
		 */
		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) {
			return Optional.ofNullable(
					physical.find(
							this.session,
							and(eq(SHA256, sha256), eq(SIZE_BYTES, sizeBytes), in(STATUS, RESERVED))).first())
					.map(MongoMetadataDocuments::physical);
		}

		/**
		 * Looks up physical metadata by its internal ID, without opening the content.
		 */
		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) {
			return Optional.ofNullable(physical.find(this.session, eq(ID, id)).first())
					.map(MongoMetadataDocuments::physical);
		}

		/**
		 * Inserts a physical metadata record and returns its assigned identity.
		 */
		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata value) throws MetadataException {
			this.requireWrite();
			Document doc = MongoMetadataDocuments.physical(this.nextId(PHYSICAL), value);
			physical.insertOne(this.session, doc);
			return MongoMetadataDocuments.physical(doc);
		}

		/**
		 * Marks retained physical content active and clears the orphaned timestamp.
		 */
		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException {
			return this.changePhysical(
					id,
					at,
					PhysicalFileStatus.ACTIVE,
					PhysicalFileStatus.ORPHANED,
					PhysicalFileStatus.ACTIVE);
		}

		/**
		 * Marks physical content unreferenced while retaining its bytes for recovery or
		 * restore.
		 */
		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException {
			return this.changePhysical(
					id,
					at,
					PhysicalFileStatus.ORPHANED,
					PhysicalFileStatus.ACTIVE,
					PhysicalFileStatus.ORPHANED);
		}

		/**
		 * Claims a physical record before deleting its bytes so it cannot be reused
		 * concurrently.
		 */
		@Override
		public PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException {
			this.requireWrite();
			if (this.countActiveUsages(id) != 0)
				throw new MetadataException("Cannot claim a physical file with active usages");
			return this.changePhysical(id, at, PhysicalFileStatus.PURGING, PhysicalFileStatus.ORPHANED);
		}

		/**
		 * Finalizes the physical record after the content deletion has completed.
		 */
		@Override
		public PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException {
			this.requireWrite();
			var current = this.findPhysicalById(id);
			if (current.isPresent()
					&& current.get().status() == PhysicalFileStatus.DELETED)
				return current.get();
			return this.changePhysical(id, at, PhysicalFileStatus.DELETED, PhysicalFileStatus.PURGING);
		}

		/**
		 * Changes physical state only if the current status permits the requested
		 * transition.
		 */
		private PhysicalFileMetadata changePhysical(
				long id,
				long at,
				PhysicalFileStatus target,
				PhysicalFileStatus... allowed) throws MetadataException {
			this.requireWrite();
			Bson filter = and(
					eq(ID, id),
					in(
							STATUS,
							java.util.Arrays.stream(allowed)
									.map(PhysicalFileStatus::getCode).toList()));
			Document doc = physical.findOneAndUpdate(
					this.session,
					filter,
					combine(
							set(STATUS, target.getCode()),
							set(STATUS_CHANGED_AT, new Date(at)),
							target == PhysicalFileStatus.DELETED ? set(DELETED_AT, new Date(at)) : unset(DELETED_AT)),
					this.after);
			if (doc == null)
				throw new MetadataException("Invalid MongoDB physical file status transition");
			return MongoMetadataDocuments.physical(doc);
		}

		/**
		 * Finds the usage record by its public UUID, including inactive records.
		 */
		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) {
			return Optional
					.ofNullable(usages.find(this.session, eq(UUID_KEY, MongoMetadataDocuments.uuid(uuid))).first())
					.map(MongoMetadataDocuments::usage);
		}

		/**
		 * Inserts a new usage pointing to existing physical metadata.
		 */
		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata value) throws MetadataException {
			this.requireWrite();
			this.requireActivePhysical(value.physicalFileId());
			Document doc = MongoMetadataDocuments.usage(this.nextId(USAGES), value);
			usages.insertOne(this.session, doc);
			return MongoMetadataDocuments.usage(doc);
		}

		/**
		 * Checks that a usage points to active physical metadata before making it
		 * available.
		 */
		private void requireActivePhysical(long id) throws MetadataException {
			if (this.findPhysicalById(id).map(PhysicalFileMetadata::status).orElse(null) != PhysicalFileStatus.ACTIVE) {
				throw new MetadataException("File usage must reference active physical content");
			}
		}

		/**
		 * Restores the usage to active state and clears its deletion timestamp.
		 */
		@Override
		public FileUsageMetadata markUsageActive(long id) throws MetadataException {
			this.requireWrite();
			Document current = usages.find(this.session, eq(ID, id)).first();
			if (current == null)
				throw new MetadataException("MongoDB file usage not found");
			this.requireActivePhysical(current.getLong(PHYSICAL_FILE_ID));
			return this.changeUsage(id, FileUsageStatus.ACTIVE, null);
		}

		/**
		 * Marks the logical usage deleted without deleting the physical bytes.
		 */
		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException {
			return this.changeUsage(id, FileUsageStatus.DELETED, new Date(at));
		}

		/**
		 * Updates the logical usage status and the associated deletion timestamp
		 * together.
		 */
		private FileUsageMetadata changeUsage(long id, FileUsageStatus status, Date deleted) throws MetadataException {
			this.requireWrite();
			Document doc = usages.findOneAndUpdate(
					this.session,
					eq(ID, id),
					combine(
							set(STATUS, status.getCode()),
							deleted == null ? unset(DELETED_AT) : set(DELETED_AT, deleted)),
					this.after);
			if (doc == null)
				throw new MetadataException("MongoDB file usage not found");
			return MongoMetadataDocuments.usage(doc);
		}

		/**
		 * Counts active references to the physical record to support orphaning and
		 * purge decisions.
		 */
		@Override
		public long countActiveUsages(long physicalId) {
			return usages.countDocuments(
					this.session,
					and(
							eq(PHYSICAL_FILE_ID, physicalId),
							eq(STATUS, FileUsageStatus.ACTIVE.getCode())));
		}
	}
}
