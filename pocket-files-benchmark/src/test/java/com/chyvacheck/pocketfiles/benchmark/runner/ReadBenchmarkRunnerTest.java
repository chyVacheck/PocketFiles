/**
 * @file ReadBenchmarkRunnerTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of ReadBenchmarkRunner.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkMode;
import com.chyvacheck.pocketfiles.benchmark.data.BenchmarkFileContentGenerator;
import com.chyvacheck.pocketfiles.benchmark.result.ReadBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.result.WriteBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.statistics.OperationStatisticsCalculator;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.service.OpenFileResult;

class ReadBenchmarkRunnerTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FILE_COUNT = 5;

	private static final int FILE_SIZE_BYTES = 64;

	private static final int READ_OPERATIONS = 20;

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
	void shouldOpenAndReadConfiguredNumberOfFiles()
			throws Exception {

		BenchmarkConfig config = createConfig(
				READ_OPERATIONS,
				"successful-read");

		PocketFiles pocketFiles = createPocketFiles(config);

		WriteBenchmarkResult writeResult = createWriteRunner(
				pocketFiles,
				config)
				.run();

		ReadBenchmarkResult readResult = new ReadBenchmarkRunner(
				pocketFiles,
				config,
				writeResult.fileUsageUuids(),
				new OperationStatisticsCalculator())
				.run();

		assertEquals(
				READ_OPERATIONS,
				readResult
						.statistics()
						.plannedOperations());

		assertEquals(
				READ_OPERATIONS,
				readResult
						.statistics()
						.completedOperations());

		assertEquals(
				(long) READ_OPERATIONS
						* FILE_SIZE_BYTES,
				readResult
						.statistics()
						.totalBytesProcessed());

		assertTrue(
				readResult
						.statistics()
						.totalDurationNanos() > 0);

		assertTrue(
				readResult
						.statistics()
						.operationsPerSecond() > 0);

		assertTrue(
				readResult
						.statistics()
						.averageLatencyNanos() > 0);
	}

	@Test
	void shouldReturnEmptyStatisticsWhenReadsAreDisabled()
			throws Exception {

		BenchmarkConfig config = createConfig(
				0,
				"disabled-read");

		PocketFiles pocketFiles = createPocketFiles(config);

		ReadBenchmarkResult result = new ReadBenchmarkRunner(
				pocketFiles,
				config,
				List.of(),
				new OperationStatisticsCalculator())
				.run();

		assertEquals(
				0,
				result.statistics().plannedOperations());

		assertEquals(
				0,
				result.statistics().completedOperations());

		assertEquals(
				0,
				result.statistics().totalBytesProcessed());
	}

	@Test
	void shouldRejectEmptyUuidListWhenReadsAreConfigured()
			throws Exception {

		BenchmarkConfig config = createConfig(
				READ_OPERATIONS,
				"empty-list");

		PocketFiles pocketFiles = createPocketFiles(config);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> new ReadBenchmarkRunner(
						pocketFiles,
						config,
						List.of(),
						new OperationStatisticsCalculator()));

		assertEquals(
				"fileUsageUuids must not be empty "
						+ "when read operations are configured",
				exception.getMessage());
	}

	@Test
	void shouldProvidePartialResultWhenPhysicalFileIsMissing()
			throws Exception {

		BenchmarkConfig config = createConfig(
				1,
				"missing-file");

		PocketFiles pocketFiles = createPocketFiles(config);

		WriteBenchmarkResult writeResult = createWriteRunner(
				pocketFiles,
				config)
				.run();

		UUID fileUsageUuid = writeResult.fileUsageUuids().get(0);

		OpenFileResult openResult = pocketFiles.open(fileUsageUuid);

		// Simulate external loss or corruption of the physical file.
		Files.delete(openResult.absolutePath());

		ReadBenchmarkRunner runner = new ReadBenchmarkRunner(
				pocketFiles,
				config,
				List.of(fileUsageUuid),
				new OperationStatisticsCalculator());

		ReadBenchmarkException exception = assertThrows(
				ReadBenchmarkException.class,
				runner::run);

		assertEquals(
				0,
				exception
						.partialResult()
						.statistics()
						.completedOperations());

		assertEquals(
				1,
				exception
						.partialResult()
						.statistics()
						.plannedOperations());
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private BenchmarkConfig createConfig(
			int readOperations,
			String runId) {

		Path runDirectory = this.temporaryDirectory.resolve(runId);

		return new BenchmarkConfig(
				runId,
				BenchmarkMode.UNIQUE,
				FILE_COUNT,
				FILE_SIZE_BYTES,
				readOperations,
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

	private WriteBenchmarkRunner createWriteRunner(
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
}
