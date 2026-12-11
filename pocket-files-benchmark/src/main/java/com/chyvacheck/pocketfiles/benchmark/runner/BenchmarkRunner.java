/**
 * @file BenchmarkRunner.java
 * @module pocket-files-benchmark
 * @description Coordinates the selected benchmark workload and its report.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import java.nio.file.Files;
import java.time.Instant;
import java.util.Objects;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.data.BenchmarkFileContentGenerator;
import com.chyvacheck.pocketfiles.benchmark.environment.BenchmarkEnvironmentCollector;
import com.chyvacheck.pocketfiles.benchmark.failure.BenchmarkFailureFactory;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkEnvironment;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkReport;
import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;
import com.chyvacheck.pocketfiles.benchmark.result.ReadBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.result.StorageStatistics;
import com.chyvacheck.pocketfiles.benchmark.result.WriteBenchmarkResult;
import com.chyvacheck.pocketfiles.benchmark.statistics.OperationStatisticsCalculator;
import com.chyvacheck.pocketfiles.benchmark.storage.StorageStatisticsCollector;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Executes a complete PocketFiles benchmark run.
 *
 * <p>
 * The benchmark consists of environment collection, sequential save
 * operations and sequential random read operations.
 */
public final class BenchmarkRunner {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final String UNKNOWN_VALUE = "unknown";

	/**
	 * ? === === === Fields === === ===
	 */

	private final BenchmarkConfig config;

	private final String pocketFilesVersion;

	private final BenchmarkEnvironmentCollector environmentCollector;

	private final OperationStatisticsCalculator statisticsCalculator;

	private final StorageStatisticsCollector storageStatisticsCollector;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a benchmark runner with standard dependencies.
	 *
	 * @param config             benchmark configuration
	 * @param pocketFilesVersion tested PocketFiles Core version
	 */
	public BenchmarkRunner(
			BenchmarkConfig config,
			String pocketFilesVersion) {

		this(
				config,
				pocketFilesVersion,
				new BenchmarkEnvironmentCollector(),
				new OperationStatisticsCalculator(),
				new StorageStatisticsCollector());
	}

	/**
	 * Creates a benchmark runner with explicit dependencies.
	 *
	 * <p>
	 * This constructor is package-private to support isolated tests.
	 *
	 * @param config               benchmark configuration
	 * @param pocketFilesVersion   tested PocketFiles Core version
	 * @param environmentCollector environment collector
	 * @param statisticsCalculator operation statistics calculator
	 */
	BenchmarkRunner(
			BenchmarkConfig config,
			String pocketFilesVersion,
			BenchmarkEnvironmentCollector environmentCollector,
			OperationStatisticsCalculator statisticsCalculator,
			StorageStatisticsCollector storageStatisticsCollector) {

		this.config = Objects.requireNonNull(
				config,
				"config must not be null");

		this.pocketFilesVersion = Objects.requireNonNull(
				pocketFilesVersion,
				"pocketFilesVersion must not be null")
				.trim();

		this.environmentCollector = Objects.requireNonNull(
				environmentCollector,
				"environmentCollector must not be null");

		this.statisticsCalculator = Objects.requireNonNull(
				statisticsCalculator,
				"statisticsCalculator must not be null");

		this.storageStatisticsCollector = Objects.requireNonNull(
				storageStatisticsCollector,
				"storageStatisticsCollector must not be null");

		if (this.pocketFilesVersion.isBlank()) {
			throw new IllegalArgumentException(
					"pocketFilesVersion must not be blank");
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Executes the complete benchmark and returns its report.
	 *
	 * <p>
	 * Benchmark failures are represented in the returned report instead of
	 * escaping from this method. Partial write or read statistics are preserved.
	 *
	 * @return completed or failed benchmark report
	 */
	public BenchmarkReport run() {
		Instant startedAt = Instant.now();

		long startedAtNanos = System.nanoTime();

		BenchmarkEnvironment environment = createFallbackEnvironment();

		OperationStatistics writeStatistics = OperationStatistics.empty(this.config.fileCount());

		OperationStatistics readStatistics = OperationStatistics.empty(this.config.readOperations());

		StorageStatistics storageStatistics = StorageStatistics.empty();

		boolean storageCreated = false;
		try {
			var storageDirectory = this.config.storageDirectory();
			if (storageDirectory.getParent() != null) {
				Files.createDirectories(storageDirectory.getParent());
			}
			// Atomically claim a new directory. Never initialize or inspect an existing store.
			Files.createDirectory(storageDirectory);
			storageCreated = true;
			environment = this.environmentCollector.collect(
					this.config.storageDirectory());

			PocketFiles pocketFiles = createPocketFiles();

			BenchmarkFileContentGenerator contentGenerator = new BenchmarkFileContentGenerator(
					this.config.mode(),
					this.config.fileSizeBytes(),
					this.config.randomSeed());

			WriteBenchmarkResult writeResult = new WriteBenchmarkRunner(
					pocketFiles,
					this.config,
					contentGenerator,
					this.statisticsCalculator)
					.run();

			writeStatistics = writeResult.statistics();

			ReadBenchmarkResult readResult = new ReadBenchmarkRunner(
					pocketFiles,
					this.config,
					writeResult.fileUsageUuids(),
					this.statisticsCalculator)
					.run();

			readStatistics = readResult.statistics();

			storageStatistics = this.storageStatisticsCollector.collect(
					this.config.storageDirectory());

			return createCompletedReport(
					startedAt,
					startedAtNanos,
					environment,
					writeStatistics,
					readStatistics,
					storageStatistics);
		} catch (WriteBenchmarkException exception) {
			writeStatistics = exception
					.partialResult()
					.statistics();

			storageStatistics = collectStorageStatisticsSafely();

			return createFailedReport(
					startedAt,
					startedAtNanos,
					environment,
					writeStatistics,
					readStatistics,
					storageStatistics,
					exception);
		} catch (ReadBenchmarkException exception) {
			readStatistics = exception
					.partialResult()
					.statistics();

			storageStatistics = collectStorageStatisticsSafely();

			return createFailedReport(
					startedAt,
					startedAtNanos,
					environment,
					writeStatistics,
					readStatistics,
					storageStatistics,
					exception);
		} catch (Exception exception) {
			if (storageCreated) {
				storageStatistics = collectStorageStatisticsSafely();
			}

			return createFailedReport(
					startedAt,
					startedAtNanos,
					environment,
					writeStatistics,
					readStatistics,
					storageStatistics,
					exception);
		}
	}

	/**
	 * Creates and initializes the PocketFiles facade.
	 */
	private PocketFiles createPocketFiles()
			throws Exception {

		PocketFilesConfig pocketFilesConfig = PocketFilesConfig.builder()
				.baseDirectory(
						this.config.storageDirectory())
				.build();

		return PocketFiles.create(
				pocketFilesConfig);
	}

	/**
	 * Attempts to collect partial storage statistics without replacing the
	 * benchmark failure that originally interrupted execution.
	 */
	private StorageStatistics collectStorageStatisticsSafely() {
		try {
			return this.storageStatisticsCollector.collect(
					this.config.storageDirectory());
		} catch (Exception ignored) {
			return StorageStatistics.empty();
		}
	}

	/**
	 * Creates a completed benchmark report.
	 */
	private BenchmarkReport createCompletedReport(
			Instant startedAt,
			long startedAtNanos,
			BenchmarkEnvironment environment,
			OperationStatistics writeStatistics,
			OperationStatistics readStatistics,
			StorageStatistics storageStatistics) {

		Instant finishedAt = Instant.now();

		long totalDurationNanos = calculateDuration(startedAtNanos);

		return BenchmarkReport.completed(
				this.pocketFilesVersion,
				startedAt,
				finishedAt,
				totalDurationNanos,
				environment,
				this.config,
				writeStatistics,
				readStatistics,
				storageStatistics);
	}

	/**
	 * Creates a failed benchmark report containing partial results.
	 */
	private BenchmarkReport createFailedReport(
			Instant startedAt,
			long startedAtNanos,
			BenchmarkEnvironment environment,
			OperationStatistics writeStatistics,
			OperationStatistics readStatistics,
			StorageStatistics storageStatistics,
			Throwable failure) {

		Instant finishedAt = Instant.now();

		long totalDurationNanos = calculateDuration(startedAtNanos);

		return BenchmarkReport.failed(
				this.pocketFilesVersion,
				startedAt,
				finishedAt,
				totalDurationNanos,
				environment,
				this.config,
				writeStatistics,
				readStatistics,
				storageStatistics,
				BenchmarkFailureFactory.from(failure));
	}

	/**
	 * Creates minimal environment information for failures that happen before
	 * filesystem inspection succeeds.
	 */
	private BenchmarkEnvironment createFallbackEnvironment() {
		Runtime runtime = Runtime.getRuntime();

		return new BenchmarkEnvironment(
				getSystemProperty("java.version"),
				getSystemProperty("java.vendor"),
				getSystemProperty("os.name"),
				getSystemProperty("os.version"),
				getSystemProperty("os.arch"),
				runtime.availableProcessors(),
				runtime.maxMemory(),
				UNKNOWN_VALUE,
				UNKNOWN_VALUE,
				0,
				0);
	}

	/**
	 * Reads a system property with a safe fallback value.
	 */
	private String getSystemProperty(String propertyName) {
		return System.getProperty(
				propertyName,
				UNKNOWN_VALUE);
	}

	/**
	 * Calculates monotonic benchmark duration.
	 */
	private long calculateDuration(
			long startedAtNanos) {

		long durationNanos = System.nanoTime() - startedAtNanos;

		return Math.max(
				durationNanos,
				0);
	}
}
