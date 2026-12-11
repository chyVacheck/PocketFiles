/**
 * @file PocketFilesMetadataStoreTest.java
 * @module pocket-files-filesystem
 * @description Verifies PocketFiles wiring with an explicitly supplied metadata store.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;
import com.chyvacheck.pocketfiles.storage.FileSystemStorage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises both content adapter entry points without SQLite on the classpath.
 */
class PocketFilesMetadataStoreTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path directory;

	/**
	 * ? === === === Tests === === ===
	 */

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void savesAndOpensWithExplicitMetadataWithoutCreatingSqliteDatabase(boolean explicit) throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var store = new SingleFileStore();
		var pocketFiles = explicit
				? PocketFiles.createWithAdapters(store, new FileSystemStorage(config))
				: PocketFiles.createWithStore(config, store);
		byte[] contents = {1, 2, 3};
		var saved = pocketFiles.save(SaveFileCommand.at(new ByteArrayInputStream(contents), "test.bin"));

		var opened = pocketFiles.open(saved.fileUsageMetadata().uuid());

		assertTrue(store.initialized);
		assertArrayEquals(contents, Files.readAllBytes(opened.absolutePath()));
		assertEquals(saved.fileUsageMetadata(), opened.fileUsageMetadata());
		assertFalse(Files.exists(this.directory.resolve("metadata.db")));
	}

	@Test
	void namesRequiredAdapterIfThereIsNoDefaultProvider() {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var failure = assertThrows(IllegalStateException.class, () -> PocketFiles.create(config));
		assertTrue(failure.getMessage().contains("No metadata backend found"));
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Minimal backend fixture; supports a single physical file and single usage.
	 */
	private static final class SingleFileStore implements MetadataStore, MetadataSession {

		/**
		 * ? === === === Fields === === ===
		 */

		private boolean initialized;
		private PhysicalFileMetadata physical;
		private FileUsageMetadata usage;

		/**
		 * ? === === === Methods === === ===
		 */

		@Override
		public void initialize() {
			this.initialized = true;
		}

		@Override
		public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
			return work.execute(this);
		}

		@Override
		public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
			return work.execute(this);
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) {
			return Optional.ofNullable(this.physical).filter(
					value -> value.sha256().equals(sha256)
							&& value.sizeBytes() == sizeBytes);
		}

		@Override
		public Optional<PhysicalFileMetadata> findPhysicalById(long id) {
			return Optional.ofNullable(this.physical).filter(value -> value.id() == id);
		}

		@Override
		public PhysicalFileMetadata insertPhysical(PhysicalFileMetadata value) {
			this.physical = PhysicalFileMetadata.at(
					1L,
					value.uuid(),
					value.originalName(),
					value.relativePath(),
					value.mimeType(),
					value.extension(),
					value.sizeBytes(),
					value.sha256(),
					value.status(),
					value.createdAt(),
					value.statusChangedAt(),
					value.deletedAt());
			return this.physical;
		}

		@Override
		public Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) {
			return Optional.ofNullable(this.usage).filter(value -> value.uuid().equals(uuid));
		}

		@Override
		public FileUsageMetadata insertUsage(FileUsageMetadata value) {
			this.usage = FileUsageMetadata.at(
					1L,
					value.uuid(),
					value.physicalFileId(),
					value.usageType(),
					value.ownerType(),
					value.ownerId(),
					value.displayName(),
					value.metadataJson(),
					value.status(),
					value.createdAt(),
					value.deletedAt());
			return this.usage;
		}

		@Override
		public PhysicalFileMetadata markPhysicalActive(long id, long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public PhysicalFileMetadata markPhysicalOrphaned(long id, long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public PhysicalFileMetadata claimPhysicalPurge(long id, long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public PhysicalFileMetadata finishPhysicalPurge(long id, long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileUsageMetadata markUsageActive(long id) {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileUsageMetadata markUsageDeleted(long id, long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long countActiveUsages(long physicalFileId) {
			throw new UnsupportedOperationException();
		}
	}
}
