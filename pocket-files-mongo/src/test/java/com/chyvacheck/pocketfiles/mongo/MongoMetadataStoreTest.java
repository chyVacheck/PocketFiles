/**
 * @file MongoMetadataStoreTest.java
 * @module pocket-files-mongo
 * @description Verifies MongoDB metadata on an isolated replica-set database.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.mongo;

/**
 * ! java imports
 */
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ! lib imports
 */
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ! my imports
 */
import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;

@Tag("mongo-integration")
class MongoMetadataStoreTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path root;
	private MongoClient client;
	private String database;
	private MongoMetadataStore store;

	/**
	 * ? === === === Methods === === ===
	 */

	@BeforeEach
	void initialize() throws Exception {
		var uri = Objects.requireNonNull(
				System.getenv("POCKETFILES_TEST_MONGO_URI"),
				"Set POCKETFILES_TEST_MONGO_URI to a test replica set");
		this.client = MongoClients.create(uri);
		this.database = "pocketfiles_test_" + UUID.randomUUID().toString().replace("-", "");
		this.store = new MongoMetadataStore(this.client, this.database);
		this.store.initialize();
	}

	@AfterEach
	void close() {
		if (this.client != null) {
			try (var opened = this.client) {
				if (this.database != null)
					opened.getDatabase(this.database).drop();
			}
		}
	}

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void roundTripsBsonAndRollsBackIoWithOneCallbackExecution() throws Exception {
		long large = 3L * 1024 * 1024 * 1024;
		long time = 1_800_000_000_123L;
		UUID usageUuid = UUID.randomUUID();
		var callbacks = new AtomicInteger();
		var failure = new IOException("Synthetic failure");
		assertSame(failure, assertThrows(IOException.class, () -> this.store.inTransactionWithIo(session -> {
			callbacks.incrementAndGet();
			var physical = session.insertPhysical(
					PhysicalFileMetadata.newFile(
							UUID.randomUUID(),
							"x.bin",
							"x.bin",
							null,
							"bin",
							large,
							"hash",
							time));
			session.insertUsage(
					FileUsageMetadata.newUsage(
							usageUuid,
							physical.id(),
							"invoice",
							"order",
							"123",
							"Document",
							"{}",
							time));
			throw failure;
		})));
		assertEquals(1, callbacks.get());
		assertFalse(this.store.wasSaveCommitted(usageUuid));
		assertTrue(this.store.read(s -> s.findPhysicalByHashAndSize("hash", large)).isEmpty());

		var saved = this.store.inTransaction(session -> {
			var physical = session.insertPhysical(
					PhysicalFileMetadata.newFile(
							UUID.randomUUID(),
							"x.bin",
							"x.bin",
							null,
							"bin",
							large,
							"hash",
							time));
			return session.insertUsage(
					FileUsageMetadata.newUsage(
							usageUuid,
							physical.id(),
							"invoice",
							"order",
							"123",
							"Document",
							"{}",
							time));
		});
		assertTrue(this.store.wasSaveCommitted(usageUuid));
		assertEquals(saved, this.store.read(s -> s.findUsageByUuid(usageUuid)).orElseThrow());
		var physical = this.store.read(s -> s.findPhysicalById(saved.physicalFileId())).orElseThrow();
		assertEquals(large, physical.sizeBytes());
		assertEquals(time, physical.createdAt());

		var docs = this.client.getDatabase(this.database).getCollection("physical_files", org.bson.BsonDocument.class);
		var raw = Objects.requireNonNull(docs.find().first());
		assertEquals(4, raw.getBinary("ui").getType());
		assertEquals(large, raw.getInt64("sz").getValue());
		assertEquals(time, raw.getDateTime("ca").getValue());
	}

	@Test
	void writesOnlyCompactKeysAndUnsetsDeletionDateOnRestore() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.root).build();
		var files = PocketFiles.createWithStore(config, this.store);
		var saved = files.save(command());
		var usageId = saved.fileUsageMetadata().uuid();
		var db = this.client.getDatabase(this.database);
		var physical = db.getCollection("physical_files");
		var usages = db.getCollection("file_usages");
		assertEquals(
				Set.of("_id", "ui", "on", "rp", "ex", "sz", "sh", "st", "ca", "sca"),
				Objects.requireNonNull(physical.find().first()).keySet());
		assertEquals(
				Set.of("_id", "ui", "pf", "ut", "st", "ca"),
				Objects.requireNonNull(usages.find().first()).keySet());

		files.delete(usageId);
		assertInstanceOf(java.util.Date.class, Objects.requireNonNull(usages.find().first()).get("da"));
		files.restore(usageId);
		assertFalse(Objects.requireNonNull(usages.find().first()).containsKey("da"));
		files.delete(usageId);
		files.purge(usageId);
		assertInstanceOf(java.util.Date.class, Objects.requireNonNull(physical.find().first()).get("da"));
	}

	@Test
	void refusesThePreviousUnreleasedLayoutWithoutChangingItsDocuments() {
		var counters = this.client.getDatabase(this.database).getCollection("counters");
		counters.replaceOne(new Document("_id", "schema"), new Document("_id", "schema").append("version", 1));
		assertThrows(MetadataException.class, this.store::initialize);
		assertEquals(
				new Document("_id", "schema").append("version", 1),
				counters.find(new Document("_id", "schema")).first());
	}

	@Test
	void deduplicatesAcrossFacadesAndReleasesHashOnlyAfterPurge() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.root).build();
		var first = PocketFiles.createWithStore(config, this.store);
		var second = PocketFiles.createWithStore(config, new MongoMetadataStore(this.client, this.database));
		var start = new CountDownLatch(1);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var left = pool.submit(() -> {
				start.await();
				return first.save(command());
			});
			var right = pool.submit(() -> {
				start.await();
				return second.save(command());
			});
			start.countDown();
			var one = left.get(10, TimeUnit.SECONDS);
			var two = right.get(10, TimeUnit.SECONDS);
			var a = one.fileUsageMetadata().uuid();
			var b = two.fileUsageMetadata().uuid();
			assertNotEquals(a, b);
			assertEquals(one.physicalFileMetadata(), two.physicalFileMetadata());
			assertEquals("abc", Files.readString(second.open(a).absolutePath()));

			first.delete(a);
			assertThrows(MetadataException.class, () -> second.purge(a));
			assertEquals(FileUsageStatus.ACTIVE, second.restore(a).status());
			first.delete(a);
			second.delete(b);
			assertEquals(PhysicalFileStatus.DELETED, first.purge(a).status());
			assertEquals(PhysicalFileStatus.DELETED, second.purge(b).status());
			assertFalse(Files.exists(one.storedFile().absolutePath()));
			var replacement = first.save(command());
			assertNotEquals(one.physicalFileMetadata().uuid(), replacement.physicalFileMetadata().uuid());
		}
	}

	@Test
	void saveRecoveryCannotDeclareRollbackWhileAnotherWriterCanCommit() throws Exception {
		var published = new CountDownLatch(1);
		var finish = new CountDownLatch(1);
		UUID usageUuid = UUID.randomUUID();
		try (var pool = Executors.newFixedThreadPool(2)) {
			var write = pool.submit(() -> this.store.inTransaction(session -> {
				var physical = session.insertPhysical(
						PhysicalFileMetadata.newFile(
								UUID.randomUUID(),
								"x",
								"x",
								null,
								null,
								1,
								"x",
								1));
				session.insertUsage(
						FileUsageMetadata.newUsage(usageUuid, physical.id(), null, null, null, null, null, 1));
				published.countDown();
				try {
					assertTrue(finish.await(5, TimeUnit.SECONDS));
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					throw new AssertionError(interrupted);
				}
				return null;
			}));
			try {
				assertTrue(published.await(5, TimeUnit.SECONDS));
				var probe = pool.submit(() -> this.store.wasSaveCommitted(usageUuid));
				assertThrows(TimeoutException.class, () -> probe.get(100, TimeUnit.MILLISECONDS));
				finish.countDown();
				write.get(5, TimeUnit.SECONDS);
				assertTrue(probe.get(5, TimeUnit.SECONDS));
			} finally {
				finish.countDown();
			}
		}
	}

	@Test
	void pendingPurgeCannotBeRestoredOrDeduplicatedAndResumesAfterReopen() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.root).build();
		var files = PocketFiles.createWithStore(config, this.store);
		var saved = files.save(command());
		var usageId = saved.fileUsageMetadata().uuid();
		files.delete(usageId);
		this.store.inTransaction(
				session -> session.claimPhysicalPurge(
						saved.physicalFileMetadata().id(),
						saved.physicalFileMetadata().createdAt() + 1));

		var reopened = PocketFiles.createWithStore(config, new MongoMetadataStore(this.client, this.database));
		assertTrue(Files.exists(saved.storedFile().absolutePath()));
		assertThrows(MetadataException.class, () -> reopened.save(command()));
		assertThrows(MetadataException.class, () -> reopened.restore(usageId));
		assertTrue(Files.exists(saved.storedFile().absolutePath()));
		assertEquals(PhysicalFileStatus.DELETED, reopened.purge(usageId).status());
		assertFalse(Files.exists(saved.storedFile().absolutePath()));
	}

	@Test
	void recoversACommittedSaveWhenTheCallerDoesNotReceiveAcknowledgement() throws Exception {
		var writes = new AtomicInteger();
		var failAfterCommit = new com.chyvacheck.pocketfiles.metadata.MetadataStore() {
			@Override
			public void initialize() throws MetadataException {
				store.initialize();
			}

			@Override
			public boolean wasSaveCommitted(UUID usageId) throws MetadataException {
				return store.wasSaveCommitted(usageId);
			}

			@Override
			public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
				return store.read(work);
			}

			@Override
			public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
				store.inTransaction(work);
				writes.incrementAndGet();
				throw new MetadataException("Synthetic lost acknowledgement after commit");
			}
		};
		var config = PocketFilesConfig.builder().baseDirectory(this.root).build();
		var saved = PocketFiles.createWithStore(config, failAfterCommit).save(command());
		var reopened = PocketFiles.createWithStore(config, this.store);
		assertEquals(1, writes.get());
		assertEquals("abc", Files.readString(reopened.open(saved.fileUsageMetadata().uuid()).absolutePath()));
		assertEquals(1L, this.client.getDatabase(this.database).getCollection("file_usages").countDocuments());
	}

	@Test
	void rejectsUnknownSchemaVersion() {
		this.client.getDatabase(this.database).getCollection("counters").updateOne(
				new Document("_id", "schema"),
				new Document("$set", new Document("v", 99)));
		var failure = assertThrows(MetadataException.class, this.store::initialize);
		assertTrue(failure.getMessage().contains("schema version"));
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static SaveFileCommand command() {
		return SaveFileCommand.at(new ByteArrayInputStream(new byte[]{97, 98, 99}), "test.bin");
	}
}
