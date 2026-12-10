/**
 * @file MongoMetadataStore.java
 * @module pocket-files-mongo
 * @description Replica-set metadata store for PocketFiles.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.mongo;

/**
 * ! java imports
 */
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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
import org.bson.Document;
import org.bson.conversions.Bson;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Indexes.ascending;
import static com.mongodb.client.model.Updates.*;
import static com.chyvacheck.pocketfiles.mongo.MongoMetadataDocuments.*;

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

/** Optional metadata adapter. The caller owns the Mongo client and filesystem root. */
public final class MongoMetadataStore implements MetadataStore {

	private static final int SCHEMA_VERSION = 2;
	private static final String SCHEMA = "schema";
	private static final String FENCE = "write-fence";
	private static final String PHYSICAL = "physical_files";
	private static final String USAGES = "file_usages";
	private static final List<Integer> RESERVED = List.of(
			PhysicalFileStatus.ACTIVE.getCode(), PhysicalFileStatus.ORPHANED.getCode(),
			PhysicalFileStatus.PURGING.getCode());
	private static final TransactionOptions TX = TransactionOptions.builder()
			.readPreference(ReadPreference.primary()).readConcern(ReadConcern.SNAPSHOT)
			.writeConcern(WriteConcern.MAJORITY).build();

	private final MongoClient client;
	private final MongoDatabase database;
	private final MongoCollection<Document> physical;
	private final MongoCollection<Document> usages;
	private final MongoCollection<Document> counters;

	/** The database must be dedicated to one logical PocketFiles root. */
	public MongoMetadataStore(MongoClient client, String databaseName) {
		this.client = Objects.requireNonNull(client, "client must not be null");
		this.database = client.getDatabase(Objects.requireNonNull(databaseName, "databaseName must not be null"))
				.withReadPreference(ReadPreference.primary()).withReadConcern(ReadConcern.MAJORITY)
				.withWriteConcern(WriteConcern.MAJORITY);
		this.physical = this.database.getCollection(PHYSICAL);
		this.usages = this.database.getCollection(USAGES);
		this.counters = this.database.getCollection("counters");
	}

	@Override
	public void initialize() throws MetadataException {
		try {
			Document hello = this.database.runCommand(new Document("hello", 1));
			if (!(hello.get("setName") instanceof String) || hello.get("logicalSessionTimeoutMinutes") == null
					|| hello.getInteger("maxWireVersion", 0) < 17) {
				throw new MetadataException("MongoDB metadata requires a MongoDB 6.0+ replica set");
			}
			this.counters.updateOne(eq(ID, SCHEMA), setOnInsert(SCHEMA_VERSION_KEY, SCHEMA_VERSION), new UpdateOptions().upsert(true));
			Document schema = this.counters.find(eq(ID, SCHEMA)).first();
			if (schema == null || !Integer.valueOf(SCHEMA_VERSION).equals(schema.get(SCHEMA_VERSION_KEY))) {
				throw new MetadataException("Unsupported MongoDB metadata schema version");
			}
			for (String key : List.of(FENCE, PHYSICAL, USAGES)) {
				this.counters.updateOne(eq(ID, key), setOnInsert(COUNTER_VALUE, 0L), new UpdateOptions().upsert(true));
			}
			this.physical.createIndex(ascending(UUID_KEY), new IndexOptions().unique(true));
			this.physical.createIndex(ascending(RELATIVE_PATH), new IndexOptions().unique(true));
			this.physical.createIndex(ascending(SHA256, SIZE_BYTES), new IndexOptions().unique(true)
					.partialFilterExpression(in(STATUS, RESERVED)));
			this.usages.createIndex(ascending(UUID_KEY), new IndexOptions().unique(true));
			this.usages.createIndex(ascending(PHYSICAL_FILE_ID, STATUS));
		} catch (MongoException failure) {
			throw new MetadataException("Initialize MongoDB metadata failed", failure);
		}
	}

	@Override
	public boolean wasSaveCommitted(UUID usageId) throws MetadataException {
		// The same fence as every writer: an unresolved earlier save cannot
		// commit after this transaction has observed an absent usage.
		return this.inTransaction(session -> session.findUsageByUuid(usageId).isPresent());
	}

	@Override
	public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
		try (ClientSession clientSession = this.client.startSession(ClientSessionOptions.builder().snapshot(true).build())) {
			return work.execute(new Session(clientSession, false));
		} catch (MongoException failure) {
			throw new MetadataException("Read MongoDB metadata failed", failure);
		}
	}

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

			for (int retry = 0; ; retry++) {
				try {
					clientSession.commitTransaction();
					return result;
				} catch (MongoException failure) {
					if (retry < 2 && failure.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL)) {
						continue;
					}
					throw new MetadataException("Commit MongoDB metadata failed", failure);
				}
			}
		} catch (MongoException failure) {
			throw new MetadataException("MongoDB metadata transaction failed", failure);
		}
	}

	private void claimFence(ClientSession session) throws MetadataException {
		// Serialize metadata writers before calling any callback that can move bytes.
		// Retry only this acquisition, never the callback.
		for (int retry = 0; ; retry++) {
			session.startTransaction(TX);
			try {
				if (this.counters.updateOne(session, eq(ID, FENCE), inc(COUNTER_VALUE, 1L)).getMatchedCount() != 1L) {
					throw new MetadataException("MongoDB metadata store is not initialized");
				}
				return;
			} catch (MongoException failure) {
				abort(session, failure);
				if (retry >= 9 || !failure.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) throw failure;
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

	private static void abort(ClientSession session, Throwable cause) {
		try {
			if (session.hasActiveTransaction()) session.abortTransaction();
		} catch (RuntimeException abortFailure) {
			cause.addSuppressed(abortFailure);
		}
	}

	private final class Session implements MetadataSession {

		private final ClientSession session;
		private final boolean writable;
		private final FindOneAndUpdateOptions after = new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER);

		private Session(ClientSession session, boolean writable) {
			this.session = session;
			this.writable = writable;
		}

		private void requireWrite() throws MetadataException {
			if (!this.writable) throw new MetadataException("Metadata read session cannot write");
		}

		private long nextId(String collection) throws MetadataException {
			var counter = counters.findOneAndUpdate(this.session, eq(ID, collection), inc(COUNTER_VALUE, 1L), this.after);
			if (counter == null || counter.getLong(COUNTER_VALUE) <= 0) throw new MetadataException("Invalid MongoDB metadata counter");
			return counter.getLong(COUNTER_VALUE);
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) {
			return Optional.ofNullable(physical.find(this.session,
					and(eq(SHA256, sha256), eq(SIZE_BYTES, sizeBytes), in(STATUS, RESERVED))).first())
					.map(MongoMetadataDocuments::physical);
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) {
			return Optional.ofNullable(physical.find(this.session, eq(ID, id)).first()).map(MongoMetadataDocuments::physical);
		}

		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata value) throws MetadataException {
			this.requireWrite();
			Document doc = MongoMetadataDocuments.physical(this.nextId(PHYSICAL), value);
			physical.insertOne(this.session, doc);
			return MongoMetadataDocuments.physical(doc);
		}

		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException {
			return this.changePhysical(id, at, PhysicalFileStatus.ACTIVE, PhysicalFileStatus.ORPHANED, PhysicalFileStatus.ACTIVE);
		}

		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException {
			return this.changePhysical(id, at, PhysicalFileStatus.ORPHANED, PhysicalFileStatus.ACTIVE, PhysicalFileStatus.ORPHANED);
		}

		@Override
		public PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException {
			this.requireWrite();
			if (this.countActiveUsages(id) != 0) throw new MetadataException("Cannot claim a physical file with active usages");
			return this.changePhysical(id, at, PhysicalFileStatus.PURGING, PhysicalFileStatus.ORPHANED);
		}

		@Override
		public PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException {
			this.requireWrite();
			var current = this.findPhysicalById(id);
			if (current.isPresent() && current.get().status() == PhysicalFileStatus.DELETED) return current.get();
			return this.changePhysical(id, at, PhysicalFileStatus.DELETED, PhysicalFileStatus.PURGING);
		}

		private PhysicalFileMetadata changePhysical(long id, long at, PhysicalFileStatus target,
				PhysicalFileStatus... allowed) throws MetadataException {
			this.requireWrite();
			Bson filter = and(eq(ID, id), in(STATUS, java.util.Arrays.stream(allowed)
					.map(PhysicalFileStatus::getCode).toList()));
			Document doc = physical.findOneAndUpdate(this.session, filter,
					combine(set(STATUS, target.getCode()), set(STATUS_CHANGED_AT, new Date(at)),
							target == PhysicalFileStatus.DELETED ? set(DELETED_AT, new Date(at)) : unset(DELETED_AT)), this.after);
			if (doc == null) throw new MetadataException("Invalid MongoDB physical file status transition");
			return MongoMetadataDocuments.physical(doc);
		}

		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) {
			return Optional.ofNullable(usages.find(this.session, eq(UUID_KEY, MongoMetadataDocuments.uuid(uuid))).first())
					.map(MongoMetadataDocuments::usage);
		}

		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata value) throws MetadataException {
			this.requireWrite();
			this.requireActivePhysical(value.physicalFileId());
			Document doc = MongoMetadataDocuments.usage(this.nextId(USAGES), value);
			usages.insertOne(this.session, doc);
			return MongoMetadataDocuments.usage(doc);
		}

		private void requireActivePhysical(long id) throws MetadataException {
			if (this.findPhysicalById(id).map(PhysicalFileMetadata::status).orElse(null) != PhysicalFileStatus.ACTIVE) {
				throw new MetadataException("File usage must reference active physical content");
			}
		}

		@Override
		public FileUsageMetadata markUsageActive(long id) throws MetadataException {
			this.requireWrite();
			Document current = usages.find(this.session, eq(ID, id)).first();
			if (current == null) throw new MetadataException("MongoDB file usage not found");
			this.requireActivePhysical(current.getLong(PHYSICAL_FILE_ID));
			return this.changeUsage(id, FileUsageStatus.ACTIVE, null);
		}

		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException {
			return this.changeUsage(id, FileUsageStatus.DELETED, new Date(at));
		}

		private FileUsageMetadata changeUsage(long id, FileUsageStatus status, Date deleted) throws MetadataException {
			this.requireWrite();
			Document doc = usages.findOneAndUpdate(this.session, eq(ID, id),
					combine(set(STATUS, status.getCode()), deleted == null ? unset(DELETED_AT) : set(DELETED_AT, deleted)), this.after);
			if (doc == null) throw new MetadataException("MongoDB file usage not found");
			return MongoMetadataDocuments.usage(doc);
		}

		@Override
		public long countActiveUsages(long physicalId) {
			return usages.countDocuments(this.session, and(eq(PHYSICAL_FILE_ID, physicalId),
					eq(STATUS, FileUsageStatus.ACTIVE.getCode())));
		}
	}
}
