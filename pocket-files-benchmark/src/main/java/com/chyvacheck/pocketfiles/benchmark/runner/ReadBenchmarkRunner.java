/**
 * @file ReadBenchmarkRunner.java
 * @module pocket-files-benchmark
 * @description Measures file reads from a prepared PocketFiles data set.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;
import com.chyvacheck.pocketfiles.benchmark.result.ReadBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.statistics.OperationStatisticsCalculator;
import com.chyvacheck.pocketfiles.service.OpenFileResult;

/**
 * Executes sequential PocketFiles open and read operations.
 */
public final class ReadBenchmarkRunner {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int MAXIMUM_READ_BUFFER_SIZE = 64 * 1024;

	/**
	 * ? === === === Fields === === ===
	 */

	private final PocketFiles pocketFiles;

	private final BenchmarkConfig config;

	private final List<UUID> fileUsageUuids;

	private final OperationStatisticsCalculator statisticsCalculator;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a read benchmark runner.
	 *
	 * @param pocketFiles          initialized PocketFiles instance
	 * @param config               benchmark configuration
	 * @param fileUsageUuids       UUIDs available for random read operations
	 * @param statisticsCalculator operation statistics calculator
	 */
	public ReadBenchmarkRunner(
			PocketFiles pocketFiles,
			BenchmarkConfig config,
			List<UUID> fileUsageUuids,
			OperationStatisticsCalculator statisticsCalculator) {

		this.pocketFiles = Objects.requireNonNull(
				pocketFiles,
				"pocketFiles must not be null");

		this.config = Objects.requireNonNull(
				config,
				"config must not be null");

		Objects.requireNonNull(
				fileUsageUuids,
				"fileUsageUuids must not be null");

		this.fileUsageUuids = List.copyOf(fileUsageUuids);

		this.statisticsCalculator = Objects.requireNonNull(
				statisticsCalculator,
				"statisticsCalculator must not be null");

		if (config.readOperations() > 0
				&& this.fileUsageUuids.isEmpty()) {

			throw new IllegalArgumentException(
					"fileUsageUuids must not be empty "
							+ "when read operations are configured");
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Executes all configured random read operations.
	 *
	 * <p>
	 * Each measured operation includes metadata lookup through
	 * {@link PocketFiles#open(UUID)}, opening the physical file and reading its
	 * complete content.
	 *
	 * @return completed read benchmark result
	 * @throws ReadBenchmarkException if an open or read operation fails
	 */
	public ReadBenchmarkResult run()
			throws ReadBenchmarkException {

		long[] latenciesNanos = new long[this.config.readOperations()];

		Random random = new Random(this.config.randomSeed());

		byte[] readBuffer = new byte[Math.min(
				this.config.fileSizeBytes(),
				MAXIMUM_READ_BUFFER_SIZE)];

		int completedOperations = 0;
		long totalBytesProcessed = 0;

		long stageStartedAt = System.nanoTime();

		try {
			for (int operationIndex = 0; operationIndex < this.config.readOperations(); operationIndex++) {

				UUID fileUsageUuid = selectFileUsageUuid(random);

				long operationStartedAt = System.nanoTime();

				OpenFileResult openResult = this.pocketFiles.open(
						fileUsageUuid);

				long bytesRead = readFile(
						openResult.absolutePath(),
						readBuffer);

				validateFileSize(
						openResult.absolutePath(),
						bytesRead);

				long operationFinishedAt = System.nanoTime();

				latenciesNanos[completedOperations] = operationFinishedAt
						- operationStartedAt;

				totalBytesProcessed = Math.addExact(
						totalBytesProcessed,
						bytesRead);

				completedOperations++;
			}
		} catch (IOException
				| MetadataException
				| RuntimeException exception) {

			long totalDurationNanos = normalizeDuration(
					System.nanoTime()
							- stageStartedAt,
					completedOperations);

			ReadBenchmarkResult partialResult = createResult(
					latenciesNanos,
					completedOperations,
					totalDurationNanos,
					totalBytesProcessed);

			throw new ReadBenchmarkException(
					"Read benchmark failed after "
							+ completedOperations
							+ " of "
							+ this.config.readOperations()
							+ " operations",
					partialResult,
					exception);
		}

		long totalDurationNanos = normalizeDuration(
				System.nanoTime()
						- stageStartedAt,
				completedOperations);

		return createResult(
				latenciesNanos,
				completedOperations,
				totalDurationNanos,
				totalBytesProcessed);
	}

	/**
	 * Selects a file usage UUID using the configured deterministic random
	 * sequence.
	 */
	private UUID selectFileUsageUuid(Random random) {
		int selectedIndex = random.nextInt(
				this.fileUsageUuids.size());

		return this.fileUsageUuids.get(
				selectedIndex);
	}

	/**
	 * Opens and fully reads one physical file.
	 */
	private long readFile(
			Path filePath,
			byte[] readBuffer) throws IOException {

		long totalBytesRead = 0;

		try (InputStream inputStream = Files.newInputStream(filePath)) {

			int bytesRead;

			while ((bytesRead = inputStream.read(readBuffer)) != -1) {

				totalBytesRead = Math.addExact(
						totalBytesRead,
						bytesRead);
			}
		}

		return totalBytesRead;
	}

	/**
	 * Verifies that the stored physical file has the configured size.
	 */
	private void validateFileSize(
			Path filePath,
			long actualSizeBytes) throws IOException {

		if (actualSizeBytes != this.config.fileSizeBytes()) {

			throw new IOException(
					"Unexpected file size for "
							+ filePath
							+ ": expected "
							+ this.config.fileSizeBytes()
							+ " bytes, but read "
							+ actualSizeBytes
							+ " bytes");
		}
	}

	/**
	 * Creates statistics from successfully completed operations.
	 */
	private ReadBenchmarkResult createResult(
			long[] latenciesNanos,
			int completedOperations,
			long totalDurationNanos,
			long totalBytesProcessed) {

		long[] completedLatencies = Arrays.copyOf(
				latenciesNanos,
				completedOperations);

		OperationStatistics statistics = this.statisticsCalculator.calculate(
				this.config.readOperations(),
				completedOperations,
				totalDurationNanos,
				completedLatencies,
				totalBytesProcessed);

		return new ReadBenchmarkResult(
				statistics);
	}

	/**
	 * Protects the statistics calculator from a theoretical zero-duration
	 * measurement when at least one operation completed.
	 */
	private long normalizeDuration(
			long durationNanos,
			int completedOperations) {

		if (completedOperations > 0
				&& durationNanos == 0) {

			return 1;
		}

		return durationNanos;
	}
}
