/**
 * @file StorageStatisticsCollectorTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of StorageStatisticsCollector.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.result.StorageStatistics;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;

class StorageStatisticsCollectorTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FILE_SIZE_BYTES = 64;

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	private Path temporaryDirectory;

	private final StorageStatisticsCollector collector = new StorageStatisticsCollector();

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCollectMetadataAndFilesystemStatistics() throws Exception {

		Path storageDirectory = this.temporaryDirectory.resolve("storage");

		PocketFiles pocketFiles = this.createPocketFiles(
				storageDirectory);

		byte[] duplicateContent = new byte[FILE_SIZE_BYTES];

		byte[] uniqueContent = new byte[FILE_SIZE_BYTES];

		uniqueContent[0] = 1;

		save(pocketFiles, duplicateContent);

		save(pocketFiles, duplicateContent);

		save(pocketFiles, uniqueContent);

		StorageStatistics statistics = this.collector.collect(
				storageDirectory);

		// Two unique contents create two physical files.
		assertEquals(2, statistics.physicalFileCount());

		// Every save operation creates a separate logical usage.
		assertEquals(3, statistics.fileUsageCount());

		assertEquals(2L * FILE_SIZE_BYTES, statistics.logicalContentSizeBytes());

		assertEquals(2, statistics.storedFileCount());

		assertTrue(statistics.databaseSizeBytes() > 0);

		assertTrue(
				statistics.totalStorageSizeBytes() >= statistics.databaseSizeBytes()
						+ statistics.logicalContentSizeBytes());

		// The files root and two SHA-256 directory branches:
		// files/, f5/, f5/a/, 16/, 16/a/.
		assertEquals(5, statistics.directoryCount());

		// The two unique contents are stored in different SHA-256 leaf directories.
		assertEquals(2, statistics.leafDirectoryCount());

		// Each SHA-256 leaf directory contains one physical file.
		assertEquals(1, statistics.maximumFilesInOneDirectory());

		assertEquals(1.0, statistics.averageFilesPerLeafDirectory(), 0.001);
	}

	@Test
	void shouldCollectEmptyInitializedStorage() throws Exception {

		Path storageDirectory = this.temporaryDirectory.resolve("empty-storage");

		this.createPocketFiles(storageDirectory);

		StorageStatistics statistics = this.collector.collect(storageDirectory);

		assertEquals(0, statistics.physicalFileCount());

		assertEquals(0, statistics.fileUsageCount());

		assertEquals(0, statistics.logicalContentSizeBytes());

		assertEquals(0, statistics.storedFileCount());

		// The files root directory exists even when no files were saved.
		assertEquals(1, statistics.directoryCount());

		assertEquals(0, statistics.leafDirectoryCount());

		assertEquals(0, statistics.maximumFilesInOneDirectory());

		assertEquals(0, statistics.averageFilesPerLeafDirectory());

		assertTrue(statistics.databaseSizeBytes() > 0);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private PocketFiles createPocketFiles(Path storageDirectory) throws Exception {
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(storageDirectory)
				.filePathLayout(Sha256FilePathLayout.standard())
				.build();

		return PocketFiles.create(config);
	}

	private void save(
			PocketFiles pocketFiles,
			byte[] content) throws Exception {
		pocketFiles.save(SaveFileCommand.at(new ByteArrayInputStream(content), "benchmark.bin"));
	}
}
