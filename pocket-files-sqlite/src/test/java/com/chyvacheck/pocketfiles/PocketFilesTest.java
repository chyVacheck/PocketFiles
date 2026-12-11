/**
 * @file PocketFilesTest.java
 * @module pocket-files-sqlite
 * @description Exercises the PocketFiles facade with local storage and SQLite.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.service.OpenFileResult;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;
import com.chyvacheck.pocketfiles.service.SaveFileResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PocketFilesTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final Instant FIXED_INSTANT = Instant.parse("2026-01-02T03:15:00Z");

	private static final Instant SECOND_FIXED_INSTANT = Instant.parse("2030-06-15T18:45:00Z");

	private static final int DISTRIBUTION_FILE_COUNT = 256;

	private static final int EXPECTED_DISTRIBUTION_DIRECTORY_COUNT = 249;

	private static final int EXPECTED_MAX_FILES_PER_DIRECTORY = 2;

	private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);

	private static final Clock SECOND_FIXED_CLOCK = Clock.fixed(SECOND_FIXED_INSTANT, ZoneOffset.UTC);

	private static final long CREATED_AT = FIXED_INSTANT.toEpochMilli();

	private static final String ORIGINAL_NAME = "photo.PNG";

	private static final String DIFFERENT_ORIGINAL_NAME = "copy.PNG";

	private static final String CONTENT = "Hello";

	private static final String DIFFERENT_CONTENT = "World";

	private static final String MIME_TYPE = "image/png";

	private static final String USAGE_TYPE = "invoice_attachment";

	private static final String OWNER_TYPE = "invoice";

	private static final String OWNER_ID = "777";

	private static final String DISPLAY_NAME = "Invoice January.pdf";

	private static final String METADATA_JSON = """
			{"source":"upload-form","category":"invoice"}
			""";

	private static final String HELLO_SHA256 = "185f8db32271fe25f561a6fc938b2e264306ec304eda518007d1764826381969";

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path tempDir;

	// ? create

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldThrowExceptionWhenConfigIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> PocketFiles.create(null, FIXED_CLOCK));

		assertEquals("config must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenClockIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> PocketFiles.create(this.createDateConfig(), null));

		assertEquals("clock must not be null", exception.getMessage());
	}

	@Test
	void shouldCreateStorageDirectoriesAndMetadataDatabase() throws IOException, MetadataException {
		PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		Path baseDirectory = this.getBaseDirectory();

		assertTrue(Files.isDirectory(baseDirectory));
		assertTrue(Files.isDirectory(baseDirectory.resolve("files")));
		assertTrue(Files.isDirectory(baseDirectory.resolve(".tmp")));
		assertTrue(Files.isRegularFile(baseDirectory.resolve("metadata.db")));
	}

	// ? save

	@Test
	void shouldSaveFileThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult result = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);

		assertNotNull(result.storedFile());
		assertNotNull(result.physicalFileMetadata());
		assertNotNull(result.fileUsageMetadata());

		assertTrue(Files.exists(result.storedFile().absolutePath()));
		assertEquals(CONTENT, Files.readString(result.storedFile().absolutePath()));

		assertEquals(result.storedFile().uuid(), result.physicalFileMetadata().uuid());
		assertEquals(ORIGINAL_NAME, result.physicalFileMetadata().originalName());
		assertEquals("png", result.physicalFileMetadata().extension());
		assertEquals(MIME_TYPE, result.physicalFileMetadata().mimeType());
		assertEquals(5L, result.physicalFileMetadata().sizeBytes());
		assertEquals(HELLO_SHA256, result.physicalFileMetadata().sha256());
		assertEquals(PhysicalFileStatus.ACTIVE, result.physicalFileMetadata().status());
		assertEquals(CREATED_AT, result.physicalFileMetadata().createdAt());
		assertEquals(CREATED_AT, result.physicalFileMetadata().statusChangedAt());

		assertNotNull(result.fileUsageMetadata().uuid());
		assertEquals(result.physicalFileMetadata().id(), result.fileUsageMetadata().physicalFileId());
		assertEquals(USAGE_TYPE, result.fileUsageMetadata().usageType());
		assertEquals(OWNER_TYPE, result.fileUsageMetadata().ownerType());
		assertEquals(OWNER_ID, result.fileUsageMetadata().ownerId());
		assertEquals(DISPLAY_NAME, result.fileUsageMetadata().displayName());
		assertEquals(METADATA_JSON.trim(), result.fileUsageMetadata().metadataJson());
		assertEquals(FileUsageStatus.ACTIVE, result.fileUsageMetadata().status());
		assertEquals(CREATED_AT, result.fileUsageMetadata().createdAt());
	}

	@Test
	void shouldSaveFileWithRequiredFieldsOnlyThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult result;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			result = pocketFiles.save(command);
		}

		assertEquals("default", result.fileUsageMetadata().usageType());
		assertNull(result.fileUsageMetadata().ownerType());
		assertNull(result.fileUsageMetadata().ownerId());
		assertNull(result.fileUsageMetadata().displayName());
		assertNull(result.fileUsageMetadata().metadataJson());

		assertEquals(ORIGINAL_NAME, result.physicalFileMetadata().originalName());
		assertEquals("png", result.physicalFileMetadata().extension());
		assertEquals(HELLO_SHA256, result.physicalFileMetadata().sha256());

		assertTrue(Files.exists(result.storedFile().absolutePath()));
	}

	@Test
	void shouldReuseExistingPhysicalFileWhenSavingSameContentThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createSha256Config(), FIXED_CLOCK);

		SaveFileResult firstResult = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);
		SaveFileResult secondResult = this.saveFile(pocketFiles, CONTENT, DIFFERENT_ORIGINAL_NAME);

		assertEquals(firstResult.physicalFileMetadata().id(), secondResult.physicalFileMetadata().id());
		assertEquals(firstResult.physicalFileMetadata().uuid(), secondResult.physicalFileMetadata().uuid());
		assertEquals(
				firstResult.physicalFileMetadata().relativePath(),
				secondResult.physicalFileMetadata().relativePath());
		assertEquals(firstResult.storedFile().absolutePath(), secondResult.storedFile().absolutePath());

		assertNotEquals(firstResult.fileUsageMetadata().id(), secondResult.fileUsageMetadata().id());
		assertNotEquals(firstResult.fileUsageMetadata().uuid(), secondResult.fileUsageMetadata().uuid());

		assertEquals(firstResult.physicalFileMetadata().id(), firstResult.fileUsageMetadata().physicalFileId());
		assertEquals(firstResult.physicalFileMetadata().id(), secondResult.fileUsageMetadata().physicalFileId());

		assertEquals(1L, this.countRegularFiles(this.getBaseDirectory().resolve("files")));
		assertEquals(0L, this.countRegularFiles(this.getBaseDirectory().resolve(".tmp")));

		assertTrue(firstResult.storedFile().relativePath().startsWith("18/5/"));
	}

	@Test
	void shouldCreateNewPhysicalFileWhenContentIsDifferentThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult firstResult = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);
		SaveFileResult secondResult = this.saveFile(pocketFiles, DIFFERENT_CONTENT, ORIGINAL_NAME);

		assertNotEquals(firstResult.physicalFileMetadata().id(), secondResult.physicalFileMetadata().id());
		assertNotEquals(firstResult.physicalFileMetadata().uuid(), secondResult.physicalFileMetadata().uuid());
		assertNotEquals(
				firstResult.physicalFileMetadata().relativePath(),
				secondResult.physicalFileMetadata().relativePath());
		assertNotEquals(firstResult.physicalFileMetadata().sha256(), secondResult.physicalFileMetadata().sha256());

		assertNotEquals(firstResult.fileUsageMetadata().id(), secondResult.fileUsageMetadata().id());
		assertNotEquals(firstResult.fileUsageMetadata().uuid(), secondResult.fileUsageMetadata().uuid());

		assertEquals(2L, this.countRegularFiles(this.getBaseDirectory().resolve("files")));
		assertEquals(0L, this.countRegularFiles(this.getBaseDirectory().resolve(".tmp")));
	}

	@Test
	void shouldSaveFileUsingSha256FilePathLayout() throws IOException, MetadataException {

		PocketFiles pocketFiles = PocketFiles.create(this.createSha256Config(), FIXED_CLOCK);

		SaveFileResult result = this.saveFile(
				pocketFiles,
				CONTENT,
				ORIGINAL_NAME);

		assertEquals(HELLO_SHA256, result.physicalFileMetadata().sha256());

		assertTrue(
				result.storedFile()
						.relativePath()
						.startsWith("18/5/"));

		assertEquals(
				result.storedFile().relativePath(),
				result.physicalFileMetadata().relativePath());

		assertTrue(Files.isRegularFile(result.storedFile().absolutePath()));

		assertEquals(CONTENT, Files.readString(result.storedFile().absolutePath()));
	}

	@Test
	void shouldDistributeManyFilesAcrossSha256Directories() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(
				this.createSha256Config(),
				FIXED_CLOCK);

		Map<String, Integer> filesByDirectory = new HashMap<>();

		for (int index = 0; index < DISTRIBUTION_FILE_COUNT; index++) {

			String content = "distribution-content-" + index;

			String originalName = "file-" + index + ".PNG";

			SaveFileResult result = this.saveFile(
					pocketFiles,
					content,
					originalName);

			String sha256 = result.physicalFileMetadata().sha256();

			String expectedDirectory = sha256.substring(0, 2)
					+ "/"
					+ sha256.substring(2, 3);

			String actualDirectory = this.extractDirectoryPath(result.storedFile().relativePath());

			assertEquals(expectedDirectory, actualDirectory);

			assertEquals(result.storedFile().relativePath(), result.physicalFileMetadata().relativePath());

			assertTrue(Files.isRegularFile(result.storedFile().absolutePath()));

			filesByDirectory.merge(
					actualDirectory,
					1,
					Integer::sum);
		}

		int maximumFilesPerDirectory = filesByDirectory.values()
				.stream()
				.mapToInt(Integer::intValue)
				.max()
				.orElse(0);

		assertEquals(EXPECTED_DISTRIBUTION_DIRECTORY_COUNT, filesByDirectory.size());

		assertEquals(EXPECTED_MAX_FILES_PER_DIRECTORY, maximumFilesPerDirectory);

		assertEquals(DISTRIBUTION_FILE_COUNT, this.countRegularFiles(this.getBaseDirectory().resolve("files")));

		assertEquals(0L, this.countRegularFiles(this.getBaseDirectory().resolve(".tmp")));
	}

	@Test
	void shouldGenerateSameHashDirectoryAtDifferentTimes()
			throws IOException, MetadataException {

		Path firstBaseDirectory = this.tempDir.resolve("first-storage");

		Path secondBaseDirectory = this.tempDir.resolve("second-storage");

		PocketFiles firstPocketFiles = PocketFiles.create(this.createSha256Config(firstBaseDirectory), FIXED_CLOCK);

		PocketFiles secondPocketFiles = PocketFiles.create(
				this.createSha256Config(secondBaseDirectory),
				SECOND_FIXED_CLOCK);

		SaveFileResult firstResult = this.saveFile(
				firstPocketFiles,
				CONTENT,
				ORIGINAL_NAME);

		SaveFileResult secondResult = this.saveFile(
				secondPocketFiles,
				CONTENT,
				ORIGINAL_NAME);

		String firstDirectory = this.extractDirectoryPath(firstResult.storedFile().relativePath());

		String secondDirectory = this.extractDirectoryPath(secondResult.storedFile().relativePath());

		assertEquals(HELLO_SHA256, firstResult.physicalFileMetadata().sha256());

		assertEquals(HELLO_SHA256, secondResult.physicalFileMetadata().sha256());

		assertEquals("18/5", firstDirectory);

		assertEquals(firstDirectory, secondDirectory);

		assertNotEquals(
				firstResult.physicalFileMetadata().createdAt(),
				secondResult.physicalFileMetadata().createdAt());
	}

	// ? open

	@Test
	void shouldOpenFileThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			saveResult = pocketFiles.save(command);
		}

		OpenFileResult openResult = pocketFiles.open(saveResult.fileUsageMetadata().uuid());

		assertEquals(saveResult.fileUsageMetadata(), openResult.fileUsageMetadata());
		assertEquals(saveResult.physicalFileMetadata(), openResult.physicalFileMetadata());
		assertEquals(saveResult.storedFile().absolutePath(), openResult.absolutePath());

		assertTrue(Files.isRegularFile(openResult.absolutePath()));
		assertEquals(CONTENT, Files.readString(openResult.absolutePath()));
	}

	@Test
	void shouldOpenFileUsingSha256FilePathLayout() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(
				this.createSha256Config(),
				FIXED_CLOCK);

		SaveFileResult saveResult = this.saveFile(
				pocketFiles,
				CONTENT,
				ORIGINAL_NAME);

		OpenFileResult openResult = pocketFiles.open(
				saveResult.fileUsageMetadata().uuid());

		assertTrue(
				saveResult.storedFile()
						.relativePath()
						.startsWith("18/5/"));

		assertEquals(
				saveResult.storedFile().relativePath(),
				saveResult.physicalFileMetadata().relativePath());

		assertEquals(
				saveResult.storedFile().absolutePath(),
				openResult.absolutePath());

		assertEquals(
				saveResult.fileUsageMetadata(),
				openResult.fileUsageMetadata());

		assertEquals(
				saveResult.physicalFileMetadata(),
				openResult.physicalFileMetadata());

		assertTrue(
				Files.isRegularFile(
						openResult.absolutePath()));

		assertEquals(
				CONTENT,
				Files.readString(
						openResult.absolutePath()));
	}

	@Test
	void shouldNotOpenDeletedFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			saveResult = pocketFiles.save(command);
		}

		pocketFiles.delete(saveResult.fileUsageMetadata().uuid());

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> pocketFiles.open(saveResult.fileUsageMetadata().uuid()));

		assertEquals(
				"File usage is not active: " + saveResult.fileUsageMetadata().uuid(),
				exception.getMessage());
	}

	@Test
	void shouldOpenRestoredFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			saveResult = pocketFiles.save(command);
		}

		pocketFiles.delete(saveResult.fileUsageMetadata().uuid());
		pocketFiles.restore(saveResult.fileUsageMetadata().uuid());

		OpenFileResult openResult = pocketFiles.open(saveResult.fileUsageMetadata().uuid());

		assertEquals(saveResult.fileUsageMetadata().uuid(), openResult.fileUsageMetadata().uuid());
		assertEquals(FileUsageStatus.ACTIVE, openResult.fileUsageMetadata().status());
		assertEquals(saveResult.storedFile().absolutePath(), openResult.absolutePath());
		assertTrue(Files.isRegularFile(openResult.absolutePath()));
		assertEquals(CONTENT, Files.readString(openResult.absolutePath()));
	}

	// ? delete

	@Test
	void shouldDeleteFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			saveResult = pocketFiles.save(command);
		}

		FileUsageMetadata deletedMetadata = pocketFiles.delete(
				saveResult.fileUsageMetadata().uuid());

		assertEquals(saveResult.fileUsageMetadata().id(), deletedMetadata.id());
		assertEquals(saveResult.fileUsageMetadata().uuid(), deletedMetadata.uuid());
		assertEquals(FileUsageStatus.DELETED, deletedMetadata.status());
		assertEquals(CREATED_AT, deletedMetadata.createdAt());
		assertEquals(CREATED_AT, deletedMetadata.deletedAt());
	}

	// ? restore

	@Test
	void shouldRestoreFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult;

		try (InputStream inputStream = this.createInputStream(CONTENT)) {
			SaveFileCommand command = SaveFileCommand.at(inputStream, ORIGINAL_NAME);

			saveResult = pocketFiles.save(command);
		}

		FileUsageMetadata deletedMetadata = pocketFiles.delete(
				saveResult.fileUsageMetadata().uuid());

		FileUsageMetadata restoredMetadata = pocketFiles.restore(
				deletedMetadata.uuid());

		assertEquals(deletedMetadata.id(), restoredMetadata.id());
		assertEquals(deletedMetadata.uuid(), restoredMetadata.uuid());
		assertEquals(deletedMetadata.physicalFileId(), restoredMetadata.physicalFileId());
		assertEquals(FileUsageStatus.ACTIVE, restoredMetadata.status());
		assertEquals(CREATED_AT, restoredMetadata.createdAt());
		assertNull(restoredMetadata.deletedAt());
	}

	// ? purge

	@Test
	void shouldPurgeDeletedFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);

		Path absolutePath = saveResult.storedFile().absolutePath();

		assertTrue(Files.exists(absolutePath));

		pocketFiles.delete(saveResult.fileUsageMetadata().uuid());

		PhysicalFileMetadata purgedPhysicalFile = pocketFiles.purge(saveResult.fileUsageMetadata().uuid());

		assertEquals(saveResult.physicalFileMetadata().id(), purgedPhysicalFile.id());
		assertEquals(saveResult.physicalFileMetadata().uuid(), purgedPhysicalFile.uuid());
		assertEquals(PhysicalFileStatus.DELETED, purgedPhysicalFile.status());
		assertEquals(FIXED_INSTANT.toEpochMilli(), purgedPhysicalFile.statusChangedAt());
		assertEquals(FIXED_INSTANT.toEpochMilli(), purgedPhysicalFile.deletedAt());
		assertFalse(Files.exists(absolutePath));
	}

	@Test
	void shouldThrowExceptionWhenPurgingActiveFileUsageThroughFacade() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);

		MetadataException exception = assertThrows(
				MetadataException.class,
				() -> pocketFiles.purge(saveResult.fileUsageMetadata().uuid()));

		assertEquals("Transaction failed", exception.getMessage());
		assertEquals(IllegalStateException.class, exception.getCause().getClass());
		assertEquals(
				"File usage must be deleted before purge: " + saveResult.fileUsageMetadata().uuid(),
				exception.getCause().getMessage());

		assertTrue(Files.exists(saveResult.storedFile().absolutePath()));
	}

	@Test
	void shouldReturnDeletedPhysicalFileWhenPurgingAlreadyPurgedFileUsageThroughFacade()
			throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(this.createDateConfig(), FIXED_CLOCK);

		SaveFileResult saveResult = this.saveFile(pocketFiles, CONTENT, ORIGINAL_NAME);

		pocketFiles.delete(saveResult.fileUsageMetadata().uuid());

		PhysicalFileMetadata firstPurge = pocketFiles.purge(saveResult.fileUsageMetadata().uuid());
		PhysicalFileMetadata secondPurge = pocketFiles.purge(saveResult.fileUsageMetadata().uuid());

		assertEquals(firstPurge.id(), secondPurge.id());
		assertEquals(firstPurge.uuid(), secondPurge.uuid());
		assertEquals(PhysicalFileStatus.DELETED, secondPurge.status());
		assertEquals(firstPurge.statusChangedAt(), secondPurge.statusChangedAt());
		assertEquals(firstPurge.deletedAt(), secondPurge.deletedAt());
	}

	// ? lifecycle

	@Test
	void shouldCompleteFileLifecycleUsingSha256FilePathLayout() throws IOException, MetadataException {
		PocketFiles pocketFiles = PocketFiles.create(
				this.createSha256Config(),
				FIXED_CLOCK);

		// Save
		SaveFileResult saveResult = this.saveFile(
				pocketFiles,
				CONTENT,
				ORIGINAL_NAME);

		Path absolutePath = saveResult.storedFile().absolutePath();

		String relativePath = saveResult.storedFile().relativePath();

		assertTrue(relativePath.startsWith("18/5/"));

		assertEquals(relativePath, saveResult.physicalFileMetadata().relativePath());

		assertTrue(Files.isRegularFile(absolutePath));

		// Open
		OpenFileResult firstOpenResult = pocketFiles.open(saveResult.fileUsageMetadata().uuid());

		assertEquals(absolutePath, firstOpenResult.absolutePath());

		assertEquals(relativePath, firstOpenResult.physicalFileMetadata().relativePath());

		assertEquals(CONTENT, Files.readString(firstOpenResult.absolutePath()));

		// Delete
		FileUsageMetadata deletedMetadata = pocketFiles.delete(saveResult.fileUsageMetadata().uuid());

		assertEquals(FileUsageStatus.DELETED, deletedMetadata.status());

		assertTrue(Files.isRegularFile(absolutePath));

		assertThrows(
				IllegalArgumentException.class,
				() -> pocketFiles.open(deletedMetadata.uuid()));

		// Restore
		FileUsageMetadata restoredMetadata = pocketFiles.restore(deletedMetadata.uuid());

		assertEquals(FileUsageStatus.ACTIVE, restoredMetadata.status());

		OpenFileResult restoredOpenResult = pocketFiles.open(restoredMetadata.uuid());

		assertEquals(absolutePath, restoredOpenResult.absolutePath());

		assertEquals(relativePath, restoredOpenResult.physicalFileMetadata().relativePath());

		assertEquals(CONTENT, Files.readString(restoredOpenResult.absolutePath()));

		// Delete and purge
		FileUsageMetadata deletedAgainMetadata = pocketFiles.delete(
				restoredMetadata.uuid());

		PhysicalFileMetadata purgedMetadata = pocketFiles.purge(
				deletedAgainMetadata.uuid());

		assertEquals(PhysicalFileStatus.DELETED, purgedMetadata.status());

		assertEquals(relativePath, purgedMetadata.relativePath());

		assertFalse(Files.exists(absolutePath));

		assertEquals(0L, this.countRegularFiles(this.getBaseDirectory().resolve(".tmp")));
	}

	// ? helpers

	/**
	 * ? === === === Methods === === ===
	 */

	private String extractDirectoryPath(String relativePath) {
		int fileSeparatorIndex = relativePath.lastIndexOf('/');

		return relativePath.substring(0, fileSeparatorIndex);
	}

	private SaveFileResult saveFile(
			PocketFiles pocketFiles,
			String content,
			String originalName) throws IOException, MetadataException {
		try (InputStream inputStream = this.createInputStream(content)) {
			SaveFileCommand command = SaveFileCommand.at(
					inputStream,
					originalName,
					MIME_TYPE,
					USAGE_TYPE,
					OWNER_TYPE,
					OWNER_ID,
					DISPLAY_NAME,
					METADATA_JSON);

			return pocketFiles.save(command);
		}
	}

	private long countRegularFiles(Path directory) throws IOException {
		if (!Files.exists(directory)) {
			return 0L;
		}

		try (Stream<Path> paths = Files.walk(directory)) {
			return paths
					.filter(Files::isRegularFile)
					.count();
		}
	}

	private PocketFilesConfig createDateConfig() {
		return PocketFilesConfig.builder()
				.baseDirectory(this.getBaseDirectory())
				.filePathLayout(DateFilePathLayout.at(DirectoryDepth.DAY))
				.build();
	}

	private PocketFilesConfig createSha256Config() {
		return this.createSha256Config(this.getBaseDirectory());
	}

	private PocketFilesConfig createSha256Config(Path baseDirectory) {
		Objects.requireNonNull(baseDirectory, "baseDirectory must not be null");

		return PocketFilesConfig.builder()
				.baseDirectory(baseDirectory)
				.filePathLayout(Sha256FilePathLayout.at(2, 1))
				.build();
	}

	private Path getBaseDirectory() {
		return this.tempDir.resolve("pocket-files");
	}

	private InputStream createInputStream(String content) {
		return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
	}
}
