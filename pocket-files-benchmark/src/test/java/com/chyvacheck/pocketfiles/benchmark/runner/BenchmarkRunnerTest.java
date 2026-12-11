/**
 * @file BenchmarkRunnerTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of BenchmarkRunner.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkMode;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkReport;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkStatus;

class BenchmarkRunnerTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FILE_COUNT = 5;

	private static final int FILE_SIZE_BYTES = 64;

	private static final int READ_OPERATIONS = 10;

	private static final long RANDOM_SEED = 42L;

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	private Path temporaryDirectory;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCompleteWriteAndReadBenchmark()
			throws Exception {

		BenchmarkConfig config = createConfig(
				this.temporaryDirectory
						.resolve("successful")
						.resolve("storage"),
				"successful");

		BenchmarkReport report = new BenchmarkRunner(
				config,
				"test-version")
				.run();

		assertEquals(
				BenchmarkStatus.COMPLETED,
				report.status());

		assertEquals(
				"test-version",
				report.pocketFilesVersion());

		assertNull(report.failure());

		assertEquals(
				FILE_COUNT,
				report
						.writeStatistics()
						.plannedOperations());

		assertEquals(
				FILE_COUNT,
				report
						.writeStatistics()
						.completedOperations());

		assertEquals(
				READ_OPERATIONS,
				report
						.readStatistics()
						.plannedOperations());

		assertEquals(
				READ_OPERATIONS,
				report
						.readStatistics()
						.completedOperations());

		assertEquals(
				(long) FILE_COUNT
						* FILE_SIZE_BYTES,
				report
						.writeStatistics()
						.totalBytesProcessed());

		assertEquals(
				(long) READ_OPERATIONS
						* FILE_SIZE_BYTES,
				report
						.readStatistics()
						.totalBytesProcessed());

		assertTrue(report.totalDurationNanos() > 0);

		assertTrue(report.finishedAt().compareTo(report.startedAt()) >= 0);

		assertNotNull(report.environment());

		assertEquals(
				FILE_COUNT,
				report
						.storageStatistics()
						.physicalFileCount());

		assertEquals(
				FILE_COUNT,
				report
						.storageStatistics()
						.fileUsageCount());

		assertEquals(
				(long) FILE_COUNT * FILE_SIZE_BYTES,
				report
						.storageStatistics()
						.logicalContentSizeBytes());

		assertEquals(
				FILE_COUNT,
				report
						.storageStatistics()
						.storedFileCount());

		assertTrue(
				report
						.storageStatistics()
						.databaseSizeBytes() > 0);

		assertTrue(
				report
						.storageStatistics()
						.totalStorageSizeBytes() > 0);
	}

	@Test
	void shouldReturnFailedReportWhenStorageCannotBeCreated()
			throws Exception {

		Path storagePath = this.temporaryDirectory
				.resolve("storage-file");

		// A regular file cannot be used as the PocketFiles storage directory.
		Files.writeString(
				storagePath,
				"not a directory");

		BenchmarkConfig config = createConfig(
				storagePath,
				"failed");

		BenchmarkReport report = new BenchmarkRunner(
				config,
				"test-version")
				.run();

		assertEquals(BenchmarkStatus.FAILED, report.status());

		assertNotNull(report.failure());

		assertTrue(
				report
						.failure()
						.exceptionType()
						.contains("FileAlreadyExistsException"));

		assertEquals(
				0,
				report
						.writeStatistics()
						.completedOperations());

		assertEquals(
				0,
				report
						.readStatistics()
						.completedOperations());

		assertTrue(
				!report
						.failure()
						.stackTrace()
						.isBlank());
	}

	@Test
	void shouldNotTouchExistingStorageDirectory() throws Exception {
		Path storage = Files.createDirectory(this.temporaryDirectory.resolve("existing"));
		Path marker = Files.writeString(storage.resolve("keep.txt"), "existing data");
		var config = createConfig(storage, "existing");

		var report = new BenchmarkRunner(config, "test-version").run();

		assertEquals(BenchmarkStatus.FAILED, report.status());
		assertTrue(report.failure().exceptionType().contains("FileAlreadyExistsException"));
		assertEquals(0, report.writeStatistics().completedOperations());
		assertEquals("existing data", Files.readString(marker));
		try (var entries = Files.list(storage)) {
			assertEquals(1, entries.count());
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private BenchmarkConfig createConfig(
			Path storageDirectory,
			String runId) {

		return new BenchmarkConfig(
				runId,
				BenchmarkMode.UNIQUE,
				FILE_COUNT,
				FILE_SIZE_BYTES,
				READ_OPERATIONS,
				RANDOM_SEED,
				storageDirectory,
				this.temporaryDirectory
						.resolve(runId)
						.resolve("reports"));
	}
}
