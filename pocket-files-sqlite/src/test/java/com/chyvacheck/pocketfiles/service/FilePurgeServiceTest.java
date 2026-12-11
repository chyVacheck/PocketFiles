/**
 * @file FilePurgeServiceTest.java
 * @module pocket-files-sqlite
 * @description Verifies physical removal after claiming an unreferenced file.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.DatabaseConnectionFactory;
import com.chyvacheck.pocketfiles.sqlite.SqliteMetadataStore;
import com.chyvacheck.pocketfiles.metadata.MetadataSchemaInitializer;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.repository.FileUsageRepository;
import com.chyvacheck.pocketfiles.metadata.repository.PhysicalFileRepository;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.storage.FileSystemStorage;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;
import com.chyvacheck.pocketfiles.storage.StorageInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilePurgeServiceTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final UUID PHYSICAL_FILE_UUID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

	private static final UUID FILE_USAGE_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static final UUID SECOND_FILE_USAGE_UUID = UUID.fromString("22222222-2222-2222-2222-222222222222");

	private static final UUID MISSING_FILE_USAGE_UUID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	private static final String ORIGINAL_NAME = "photo.png";

	private static final String RELATIVE_PATH = "2026/01/02/550e8400-e29b-41d4-a716-446655440000.png";

	private static final String MIME_TYPE = "image/png";

	private static final String EXTENSION = "png";

	private static final long SIZE_BYTES = 5L;

	private static final String SHA256 = "185f8db32271fe25f561a6fc938b2e264306ec304eda518007d1764826381969";

	private static final String USAGE_TYPE = "invoice_attachment";

	private static final String OWNER_TYPE = "invoice";

	private static final String OWNER_ID = "777";

	private static final String DISPLAY_NAME = "Invoice January.pdf";

	private static final String METADATA_JSON = """
			{"source":"upload-form","category":"invoice"}
			""";

	private static final long CREATED_AT = 1760000000000L;

	private static final long DELETED_AT = 1760000005000L;

	private static final Instant FIXED_INSTANT = Instant.parse("2026-01-02T03:15:05Z");

	private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);

	private static final long PURGED_AT = FIXED_INSTANT.toEpochMilli();

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path tempDir;

	// ? constructor

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldThrowExceptionWhenMetadataStoreIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new FilePurgeService(
						null,
						new FileSystemStorage(this.createConfig()),
						FIXED_CLOCK));

		assertEquals("metadataStore must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenStorageIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new FilePurgeService(
						new SqliteMetadataStore(this.createDatabaseConnectionFactory()),
						null,
						FIXED_CLOCK));

		assertEquals("storage must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenClockIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new FilePurgeService(
						new SqliteMetadataStore(this.createDatabaseConnectionFactory()),
						new FileSystemStorage(this.createConfig()),
						null));

		assertEquals("clock must not be null", exception.getMessage());
	}

	@Test
	void committedPurgeClaimBlocksRestoreAndDeduplicationOnAnotherConnection() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.tempDir).build();
		var files = PocketFiles.create(config);
		var saved = saveSample(files);
		var usage = saved.fileUsageMetadata().uuid();
		var path = saved.storedFile().absolutePath();
		files.delete(usage);

		var committed = new CountDownLatch(1);
		var proceed = new CountDownLatch(1);
		var purge = PocketFiles.createWithStore(config, new InterceptedStore(new SqliteMetadataStore(config)) {
			@Override
			void afterWrite(int transaction) throws MetadataException {
				if (transaction != 1)
					return;
				committed.countDown();
				try {
					if (!proceed.await(5, TimeUnit.SECONDS))
						throw new MetadataException("Timed out waiting for test");
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					throw new MetadataException("Interrupted test", interrupted);
				}
			}
		});
		try (var executor = Executors.newSingleThreadExecutor()) {
			var future = executor.submit(() -> purge.purge(usage));
			try {
				assertTrue(committed.await(5, TimeUnit.SECONDS));
				assertTrue(Files.exists(path));
				assertThrows(MetadataException.class, () -> files.restore(usage));
				assertThrows(MetadataException.class, () -> saveSample(files));
			} finally {
				proceed.countDown();
			}
			assertEquals(PhysicalFileStatus.DELETED, future.get(5, TimeUnit.SECONDS).status());
		}
		assertFalse(Files.exists(path));
		var next = saveSample(files);
		assertFalse(next.physicalFileMetadata().uuid().equals(saved.physicalFileMetadata().uuid()));
		assertEquals("Purge race", Files.readString(files.open(next.fileUsageMetadata().uuid()).absolutePath()));
	}

	@Test
	void retryFinishesPurgeWhenPreviousAttemptDeletedBytesButDidNotFinalize() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.tempDir).build();
		var files = PocketFiles.create(config);
		var saved = saveSample(files);
		var usage = saved.fileUsageMetadata().uuid();
		files.delete(usage);

		var faulty = PocketFiles.createWithStore(config, new InterceptedStore(new SqliteMetadataStore(config)) {
			@Override
			void beforeWrite(int transaction) throws MetadataException {
				if (transaction == 2)
					throw new MetadataException("Simulated interruption before finalization");
			}
		});
		assertThrows(MetadataException.class, () -> faulty.purge(usage));
		assertFalse(Files.exists(saved.storedFile().absolutePath()));
		assertThrows(MetadataException.class, () -> files.restore(usage));
		var purged = files.purge(usage);
		assertEquals(PhysicalFileStatus.DELETED, purged.status());
		assertEquals(purged, files.purge(usage));
	}

	@Test
	void deletionFailureRetainsClaimAndRetryCanFinish() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.tempDir).build();
		var files = PocketFiles.create(config);
		var saved = saveSample(files);
		var usage = saved.fileUsageMetadata().uuid();
		files.delete(usage);

		var path = saved.storedFile().absolutePath();
		var bytes = Files.readAllBytes(path);
		Files.delete(path);
		Files.createDirectory(path);
		var blocker = Files.write(path.resolve("blocker"), bytes);
		assertThrows(IOException.class, () -> files.purge(usage));
		assertThrows(MetadataException.class, () -> files.restore(usage));

		Files.delete(blocker);
		Files.delete(path);
		Files.write(path, bytes);
		assertEquals(PhysicalFileStatus.DELETED, files.purge(usage).status());
		assertFalse(Files.exists(path));
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static SaveFileResult saveSample(PocketFiles files) throws IOException, MetadataException {
		return files.save(
				SaveFileCommand.at(
						new ByteArrayInputStream("Purge race".getBytes(StandardCharsets.UTF_8)),
						"race.txt"));
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Lets tests stop between transactions without delaying any SQLite lock.
	 */
	private abstract static class InterceptedStore implements MetadataStore {

		/**
		 * ? === === === Fields === === ===
		 */

		private final MetadataStore delegate;
		private final AtomicInteger writes = new AtomicInteger();

		/**
		 * ? === === === Constructors === === ===
		 */

		InterceptedStore(MetadataStore delegate) {
			this.delegate = delegate;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		@Override
		public void initialize() throws MetadataException {
			this.delegate.initialize();
		}

		@Override
		public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
			return this.delegate.read(work);
		}

		@Override
		public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
			int transaction = this.writes.incrementAndGet();
			this.beforeWrite(transaction);
			var result = this.delegate.inTransaction(work);
			this.afterWrite(transaction);
			return result;
		}

		void beforeWrite(int transaction) throws MetadataException {
		}

		void afterWrite(int transaction) throws MetadataException {
		}
	}

	// ? purge

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldThrowExceptionWhenFileUsageUuidIsNull() throws IOException, SQLException, MetadataException {
		FilePurgeService filePurgeService = this.createInitializedFilePurgeService();

		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> filePurgeService.purge(null));

		assertEquals("fileUsageUuid must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenFileUsageIsNotFound() throws IOException, SQLException, MetadataException {
		FilePurgeService filePurgeService = this.createInitializedFilePurgeService();

		MetadataException exception = assertThrows(
				MetadataException.class,
				() -> filePurgeService.purge(MISSING_FILE_USAGE_UUID));

		assertEquals("Transaction failed", exception.getMessage());
		assertEquals(IllegalArgumentException.class, exception.getCause().getClass());
		assertEquals("File usage not found: " + MISSING_FILE_USAGE_UUID, exception.getCause().getMessage());
	}

	@Test
	void shouldThrowExceptionWhenFileUsageIsActive() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata activeFileUsage = this.insertActiveFileUsage(context.databaseConnectionFactory());

		MetadataException exception = assertThrows(
				MetadataException.class,
				() -> context.filePurgeService().purge(activeFileUsage.uuid()));

		assertEquals("Transaction failed", exception.getMessage());
		assertEquals(IllegalStateException.class, exception.getCause().getClass());
		assertEquals(
				"File usage must be deleted before purge: " + activeFileUsage.uuid(),
				exception.getCause().getMessage());
	}

	@Test
	void shouldThrowExceptionWhenPhysicalFileIsNotOrphaned() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata deletedFileUsage = this.insertDeletedFileUsageWithoutOrphanedPhysicalFile(
				context.databaseConnectionFactory());

		MetadataException exception = assertThrows(
				MetadataException.class,
				() -> context.filePurgeService().purge(deletedFileUsage.uuid()));

		assertEquals("Transaction failed", exception.getMessage());
		assertEquals(IllegalStateException.class, exception.getCause().getClass());
		assertEquals(
				"Physical file must be orphaned before purge: " + PHYSICAL_FILE_UUID,
				exception.getCause().getMessage());
	}

	@Test
	void shouldThrowExceptionWhenPhysicalFileHasActiveUsages() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata deletedFileUsage = this.insertDeletedFileUsageWithAnotherActiveUsage(
				context.databaseConnectionFactory());

		MetadataException exception = assertThrows(
				MetadataException.class,
				() -> context.filePurgeService().purge(deletedFileUsage.uuid()));

		assertEquals("Transaction failed", exception.getMessage());
		assertEquals(IllegalStateException.class, exception.getCause().getClass());
		assertEquals(
				"Cannot purge physical file with active usages: " + PHYSICAL_FILE_UUID,
				exception.getCause().getMessage());
	}

	@Test
	void shouldPurgeDeletedFileUsage() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata deletedFileUsage = this.insertDeletedFileUsageWithOrphanedPhysicalFile(
				context.databaseConnectionFactory());

		Path filePath = this.createStoredFile(context.storageDirectories());

		PhysicalFileMetadata purgedPhysicalFile = context.filePurgeService().purge(deletedFileUsage.uuid());

		assertEquals(deletedFileUsage.physicalFileId(), purgedPhysicalFile.id());
		assertEquals(PHYSICAL_FILE_UUID, purgedPhysicalFile.uuid());
		assertEquals(PhysicalFileStatus.DELETED, purgedPhysicalFile.status());
		assertEquals(PURGED_AT, purgedPhysicalFile.statusChangedAt());
		assertEquals(PURGED_AT, purgedPhysicalFile.deletedAt());
		assertFalse(Files.exists(filePath));
	}

	@Test
	void shouldReturnPhysicalFileWhenItIsAlreadyDeleted() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata deletedFileUsage = this.insertDeletedFileUsageWithDeletedPhysicalFile(
				context.databaseConnectionFactory());

		PhysicalFileMetadata purgedPhysicalFile = context.filePurgeService().purge(deletedFileUsage.uuid());

		assertEquals(deletedFileUsage.physicalFileId(), purgedPhysicalFile.id());
		assertEquals(PHYSICAL_FILE_UUID, purgedPhysicalFile.uuid());
		assertEquals(PhysicalFileStatus.DELETED, purgedPhysicalFile.status());
		assertEquals(DELETED_AT, purgedPhysicalFile.statusChangedAt());
		assertEquals(DELETED_AT, purgedPhysicalFile.deletedAt());
	}

	@Test
	void shouldPersistPurgedPhysicalFile() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();
		FileUsageMetadata deletedFileUsage = this.insertDeletedFileUsageWithOrphanedPhysicalFile(
				context.databaseConnectionFactory());

		this.createStoredFile(context.storageDirectories());

		context.filePurgeService().purge(deletedFileUsage.uuid());

		try (Connection connection = context.databaseConnectionFactory().createConnection()) {
			PhysicalFileRepository physicalFileRepository = new PhysicalFileRepository();

			PhysicalFileMetadata foundPhysicalFile = physicalFileRepository.findById(
					connection,
					deletedFileUsage.physicalFileId())
					.orElseThrow();

			assertEquals(PhysicalFileStatus.DELETED, foundPhysicalFile.status());
			assertEquals(PURGED_AT, foundPhysicalFile.statusChangedAt());
			assertEquals(PURGED_AT, foundPhysicalFile.deletedAt());
		}
	}

	// ? helpers

	/**
	 * ? === === === Methods === === ===
	 */

	private FilePurgeService createInitializedFilePurgeService() throws IOException, SQLException, MetadataException {
		TestContext context = this.createTestContext();

		return context.filePurgeService();
	}

	private TestContext createTestContext() throws IOException, SQLException, MetadataException {
		StorageDirectories storageDirectories = this.createInitializedStorageDirectories();
		DatabaseConnectionFactory databaseConnectionFactory = new DatabaseConnectionFactory(
				storageDirectories.getDatabasePath());

		new MetadataSchemaInitializer(databaseConnectionFactory).initialize();

		FilePurgeService filePurgeService = new FilePurgeService(
				new SqliteMetadataStore(databaseConnectionFactory),
				new FileSystemStorage(this.createConfig()),
				FIXED_CLOCK);

		return new TestContext(
				filePurgeService,
				databaseConnectionFactory,
				storageDirectories);
	}

	private FileUsageMetadata insertActiveFileUsage(DatabaseConnectionFactory databaseConnectionFactory)
			throws SQLException {
		PhysicalFileMetadata physicalFileMetadata = this.insertPhysicalFile(databaseConnectionFactory);

		return this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				FILE_USAGE_UUID);
	}

	private FileUsageMetadata insertDeletedFileUsageWithoutOrphanedPhysicalFile(
			DatabaseConnectionFactory databaseConnectionFactory) throws SQLException {
		PhysicalFileMetadata physicalFileMetadata = this.insertPhysicalFile(databaseConnectionFactory);
		FileUsageMetadata fileUsageMetadata = this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				FILE_USAGE_UUID);

		return this.markFileUsageDeleted(
				databaseConnectionFactory,
				fileUsageMetadata.id());
	}

	private FileUsageMetadata insertDeletedFileUsageWithOrphanedPhysicalFile(
			DatabaseConnectionFactory databaseConnectionFactory) throws SQLException {
		PhysicalFileMetadata physicalFileMetadata = this.insertPhysicalFile(databaseConnectionFactory);
		FileUsageMetadata fileUsageMetadata = this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				FILE_USAGE_UUID);

		FileUsageMetadata deletedFileUsage = this.markFileUsageDeleted(
				databaseConnectionFactory,
				fileUsageMetadata.id());

		this.markPhysicalFileOrphaned(
				databaseConnectionFactory,
				physicalFileMetadata.id());

		return deletedFileUsage;
	}

	private FileUsageMetadata insertDeletedFileUsageWithAnotherActiveUsage(
			DatabaseConnectionFactory databaseConnectionFactory) throws SQLException {
		PhysicalFileMetadata physicalFileMetadata = this.insertPhysicalFile(databaseConnectionFactory);

		FileUsageMetadata fileUsageMetadata = this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				FILE_USAGE_UUID);

		this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				SECOND_FILE_USAGE_UUID);

		FileUsageMetadata deletedFileUsage = this.markFileUsageDeleted(
				databaseConnectionFactory,
				fileUsageMetadata.id());

		this.markPhysicalFileOrphaned(
				databaseConnectionFactory,
				physicalFileMetadata.id());

		return deletedFileUsage;
	}

	private FileUsageMetadata insertDeletedFileUsageWithDeletedPhysicalFile(
			DatabaseConnectionFactory databaseConnectionFactory) throws SQLException {
		PhysicalFileMetadata physicalFileMetadata = this.insertPhysicalFile(databaseConnectionFactory);
		FileUsageMetadata fileUsageMetadata = this.insertFileUsage(
				databaseConnectionFactory,
				physicalFileMetadata.id(),
				FILE_USAGE_UUID);

		FileUsageMetadata deletedFileUsage = this.markFileUsageDeleted(
				databaseConnectionFactory,
				fileUsageMetadata.id());

		this.markPhysicalFileDeleted(
				databaseConnectionFactory,
				physicalFileMetadata.id());

		return deletedFileUsage;
	}

	private PhysicalFileMetadata insertPhysicalFile(DatabaseConnectionFactory databaseConnectionFactory)
			throws SQLException {
		PhysicalFileRepository physicalFileRepository = new PhysicalFileRepository();

		try (Connection connection = databaseConnectionFactory.createConnection()) {
			return physicalFileRepository.insert(
					connection,
					this.createNewPhysicalFileMetadata());
		}
	}

	private FileUsageMetadata insertFileUsage(
			DatabaseConnectionFactory databaseConnectionFactory,
			long physicalFileId,
			UUID fileUsageUuid) throws SQLException {
		FileUsageRepository fileUsageRepository = new FileUsageRepository();

		try (Connection connection = databaseConnectionFactory.createConnection()) {
			return fileUsageRepository.insert(
					connection,
					this.createNewFileUsageMetadata(physicalFileId, fileUsageUuid));
		}
	}

	private FileUsageMetadata markFileUsageDeleted(
			DatabaseConnectionFactory databaseConnectionFactory,
			long fileUsageId) throws SQLException {
		FileUsageRepository fileUsageRepository = new FileUsageRepository();

		try (Connection connection = databaseConnectionFactory.createConnection()) {
			return fileUsageRepository.markDeleted(
					connection,
					fileUsageId,
					DELETED_AT);
		}
	}

	private PhysicalFileMetadata markPhysicalFileOrphaned(
			DatabaseConnectionFactory databaseConnectionFactory,
			long physicalFileId) throws SQLException {
		PhysicalFileRepository physicalFileRepository = new PhysicalFileRepository();

		try (Connection connection = databaseConnectionFactory.createConnection()) {
			return physicalFileRepository.markOrphaned(
					connection,
					physicalFileId,
					DELETED_AT);
		}
	}

	private PhysicalFileMetadata markPhysicalFileDeleted(
			DatabaseConnectionFactory databaseConnectionFactory,
			long physicalFileId) throws SQLException {
		PhysicalFileRepository physicalFileRepository = new PhysicalFileRepository();

		try (Connection connection = databaseConnectionFactory.createConnection()) {
			return physicalFileRepository.markDeleted(
					connection,
					physicalFileId,
					DELETED_AT);
		}
	}

	private Path createStoredFile(StorageDirectories storageDirectories) throws IOException {
		Path filePath = storageDirectories.resolveFilePath(RELATIVE_PATH);

		Files.createDirectories(filePath.getParent());
		Files.writeString(filePath, "Hello");

		return filePath;
	}

	private PhysicalFileMetadata createNewPhysicalFileMetadata() {
		return PhysicalFileMetadata.newFile(
				PHYSICAL_FILE_UUID,
				ORIGINAL_NAME,
				RELATIVE_PATH,
				MIME_TYPE,
				EXTENSION,
				SIZE_BYTES,
				SHA256,
				CREATED_AT);
	}

	private FileUsageMetadata createNewFileUsageMetadata(long physicalFileId, UUID fileUsageUuid) {
		return FileUsageMetadata.newUsage(
				fileUsageUuid,
				physicalFileId,
				USAGE_TYPE,
				OWNER_TYPE,
				OWNER_ID,
				DISPLAY_NAME,
				METADATA_JSON,
				CREATED_AT);
	}

	private DatabaseConnectionFactory createDatabaseConnectionFactory() {
		return new DatabaseConnectionFactory(this.createStorageDirectories().getDatabasePath());
	}

	private StorageDirectories createInitializedStorageDirectories() throws IOException {
		StorageDirectories storageDirectories = this.createStorageDirectories();

		new StorageInitializer(storageDirectories).initialize();

		return storageDirectories;
	}

	private StorageDirectories createStorageDirectories() {
		return new StorageDirectories(this.createConfig());
	}

	private PocketFilesConfig createConfig() {
		return PocketFilesConfig.builder()
				.baseDirectory(this.tempDir.resolve("pocket-files"))
				.build();
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	private record TestContext(
			FilePurgeService filePurgeService,
			DatabaseConnectionFactory databaseConnectionFactory,
			StorageDirectories storageDirectories) {
	}
}
