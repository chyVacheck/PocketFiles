/**
 * @file WriteBenchmarkRunnerTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of WriteBenchmarkRunner.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkMode;
import com.chyvacheck.pocketfiles.benchmark.data.BenchmarkFileContentGenerator;
import com.chyvacheck.pocketfiles.benchmark.result.WriteBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.statistics.OperationStatisticsCalculator;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.service.OpenFileResult;

class WriteBenchmarkRunnerTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FILE_COUNT = 5;

	private static final int FILE_SIZE_BYTES = 64;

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
	void shouldSaveUniquePhysicalFiles() throws Exception {
		BenchmarkConfig config = createConfig(
				BenchmarkMode.UNIQUE,
				"unique");

		PocketFiles pocketFiles = createPocketFiles(config);

		WriteBenchmarkResult result = createRunner(
				pocketFiles,
				config)
				.run();

		assertEquals(
				FILE_COUNT,
				result.statistics().plannedOperations());

		assertEquals(
				FILE_COUNT,
				result.statistics().completedOperations());

		assertEquals(
				(long) FILE_COUNT * FILE_SIZE_BYTES,
				result.statistics().totalBytesProcessed());

		assertEquals(
				FILE_COUNT,
				result.fileUsageUuids().size());

		assertEquals(
				FILE_COUNT,
				new HashSet<>(
						result.fileUsageUuids())
						.size());

		Set<Path> storedPaths = openStoredPaths(
				pocketFiles,
				result);

		// Unique content must produce one physical file per save.
		assertEquals(
				FILE_COUNT,
				storedPaths.size());

		assertTrue(
				result.statistics()
						.totalDurationNanos() > 0);

		assertTrue(
				result.statistics()
						.operationsPerSecond() > 0);
	}

	@Test
	void shouldDeduplicateIdenticalPhysicalFiles()
			throws Exception {

		BenchmarkConfig config = createConfig(
				BenchmarkMode.DUPLICATE,
				"duplicate");

		PocketFiles pocketFiles = createPocketFiles(config);

		WriteBenchmarkResult result = createRunner(
				pocketFiles,
				config)
				.run();

		assertEquals(
				FILE_COUNT,
				result.statistics().completedOperations());

		assertEquals(
				FILE_COUNT,
				result.fileUsageUuids().size());

		Set<Path> storedPaths = openStoredPaths(
				pocketFiles,
				result);

		// All usage UUIDs must reference one deduplicated physical file.
		assertEquals(
				1,
				storedPaths.size());
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private BenchmarkConfig createConfig(
			BenchmarkMode mode,
			String runId) {

		Path runDirectory = this.temporaryDirectory.resolve(runId);

		return new BenchmarkConfig(
				runId,
				mode,
				FILE_COUNT,
				FILE_SIZE_BYTES,
				0,
				RANDOM_SEED,
				runDirectory.resolve("storage"),
				runDirectory.resolve("reports"));
	}

	private PocketFiles createPocketFiles(
			BenchmarkConfig config) throws Exception {

		PocketFilesConfig pocketFilesConfig = PocketFilesConfig.builder()
				.baseDirectory(
						config.storageDirectory())
				.build();

		return PocketFiles.create(
				pocketFilesConfig);
	}

	private WriteBenchmarkRunner createRunner(
			PocketFiles pocketFiles,
			BenchmarkConfig config) {

		BenchmarkFileContentGenerator contentGenerator = new BenchmarkFileContentGenerator(
				config.mode(),
				config.fileSizeBytes(),
				config.randomSeed());

		return new WriteBenchmarkRunner(
				pocketFiles,
				config,
				contentGenerator,
				new OperationStatisticsCalculator());
	}

	private Set<Path> openStoredPaths(
			PocketFiles pocketFiles,
			WriteBenchmarkResult result)
			throws Exception {

		Set<Path> storedPaths = new HashSet<>();

		for (UUID fileUsageUuid : result.fileUsageUuids()) {

			OpenFileResult openResult = pocketFiles.open(fileUsageUuid);

			storedPaths.add(
					openResult.absolutePath());
		}

		return storedPaths;
	}
}
