/**
 * @file WriteBenchmarkRunner.java
 * @module pocket-files-benchmark
 * @description Measures upload operations against a configured PocketFiles instance.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.data.BenchmarkFileContentGenerator;
import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;
import com.chyvacheck.pocketfiles.benchmark.result.WriteBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.statistics.OperationStatisticsCalculator;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;
import com.chyvacheck.pocketfiles.service.SaveFileResult;

/**
 * Executes sequential PocketFiles save operations and collects their latency.
 */
public final class WriteBenchmarkRunner {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final String ORIGINAL_FILE_NAME = "benchmark.bin";

	/**
	 * ? === === === Fields === === ===
	 */

	private final PocketFiles pocketFiles;

	private final BenchmarkConfig config;

	private final BenchmarkFileContentGenerator contentGenerator;

	private final OperationStatisticsCalculator statisticsCalculator;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a write benchmark runner.
	 *
	 * @param pocketFiles          initialized PocketFiles instance
	 * @param config               benchmark configuration
	 * @param contentGenerator     benchmark content generator
	 * @param statisticsCalculator operation statistics calculator
	 */
	public WriteBenchmarkRunner(
			PocketFiles pocketFiles,
			BenchmarkConfig config,
			BenchmarkFileContentGenerator contentGenerator,
			OperationStatisticsCalculator statisticsCalculator) {

		this.pocketFiles = Objects.requireNonNull(
				pocketFiles,
				"pocketFiles must not be null");

		this.config = Objects.requireNonNull(
				config,
				"config must not be null");

		this.contentGenerator = Objects.requireNonNull(
				contentGenerator,
				"contentGenerator must not be null");

		this.statisticsCalculator = Objects.requireNonNull(
				statisticsCalculator,
				"statisticsCalculator must not be null");

		if (contentGenerator.fileSizeBytes() != config.fileSizeBytes()) {

			throw new IllegalArgumentException(
					"contentGenerator file size must equal "
							+ "configured file size");
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Executes all configured save operations.
	 *
	 * <p>
	 * Content generation and command construction are performed outside the
	 * individual latency measurement. The total stage duration still represents
	 * the complete sequential benchmark loop.
	 *
	 * @return completed write benchmark result
	 * @throws WriteBenchmarkException if a save operation fails
	 */
	public WriteBenchmarkResult run()
			throws WriteBenchmarkException {

		long[] latenciesNanos = new long[this.config.fileCount()];

		List<UUID> fileUsageUuids = new ArrayList<>(this.config.fileCount());

		long stageStartedAt = System.nanoTime();

		try {
			for (int operationIndex = 0; operationIndex < this.config.fileCount(); operationIndex++) {

				byte[] content = this.contentGenerator.generate(
						operationIndex);

				SaveFileCommand command = SaveFileCommand.at(
						new ByteArrayInputStream(content),
						ORIGINAL_FILE_NAME);

				long operationStartedAt = System.nanoTime();

				SaveFileResult saveResult = this.pocketFiles.save(command);

				long operationFinishedAt = System.nanoTime();

				latenciesNanos[operationIndex] = operationFinishedAt
						- operationStartedAt;

				fileUsageUuids.add(
						saveResult
								.fileUsageMetadata()
								.uuid());
			}
		} catch (IOException
				| MetadataException
				| RuntimeException exception) {

			long totalDurationNanos = normalizeDuration(
					System.nanoTime()
							- stageStartedAt,
					fileUsageUuids.size());

			WriteBenchmarkResult partialResult = createResult(
					latenciesNanos,
					fileUsageUuids,
					totalDurationNanos);

			throw new WriteBenchmarkException(
					"Write benchmark failed after "
							+ fileUsageUuids.size()
							+ " of "
							+ this.config.fileCount()
							+ " operations",
					partialResult,
					exception);
		}

		long totalDurationNanos = normalizeDuration(
				System.nanoTime()
						- stageStartedAt,
				fileUsageUuids.size());

		return createResult(
				latenciesNanos,
				fileUsageUuids,
				totalDurationNanos);
	}

	/**
	 * Creates statistics from all successfully completed operations.
	 */
	private WriteBenchmarkResult createResult(
			long[] latenciesNanos,
			List<UUID> fileUsageUuids,
			long totalDurationNanos) {

		int completedOperations = fileUsageUuids.size();

		long[] completedLatencies = Arrays.copyOf(
				latenciesNanos,
				completedOperations);

		long totalBytesProcessed = (long) completedOperations
				* this.config.fileSizeBytes();

		OperationStatistics statistics = this.statisticsCalculator.calculate(
				this.config.fileCount(),
				completedOperations,
				totalDurationNanos,
				completedLatencies,
				totalBytesProcessed);

		return new WriteBenchmarkResult(
				statistics,
				fileUsageUuids);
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
