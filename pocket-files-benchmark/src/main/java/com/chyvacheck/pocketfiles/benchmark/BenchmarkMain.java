/**
 * @file BenchmarkMain.java
 * @module pocket-files-benchmark
 * @description Runs PocketFiles performance benchmarks from the command line.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkReport;
import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;
import com.chyvacheck.pocketfiles.benchmark.result.StorageStatistics;
import com.chyvacheck.pocketfiles.benchmark.runner.BenchmarkRunner;

/**
 * Entry point for PocketFiles benchmark execution.
 */
public final class BenchmarkMain {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final double NANOS_PER_MILLISECOND = 1_000_000.0;

	private static final double BYTES_PER_MEBIBYTE = 1024.0 * 1024.0;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents construction of this utility class.
	 */
	private BenchmarkMain() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Parses configuration, executes the benchmark and prints its result.
	 *
	 * @param args benchmark command-line arguments
	 */
	public static void main(String[] args) {
		String pocketFilesVersion = System.getProperty(
				"pocketFilesBenchmark.version",
				"unknown");

		BenchmarkConfig config = BenchmarkConfig.fromArguments(args);

		printConfiguration(
				pocketFilesVersion,
				config);

		BenchmarkReport report = new BenchmarkRunner(
				config,
				pocketFilesVersion)
				.run();

		printReport(report);

		if (report.failure() != null) {
			System.exit(1);
		}
	}

	/**
	 * Prints the configuration before benchmark execution.
	 */
	private static void printConfiguration(
			String pocketFilesVersion,
			BenchmarkConfig config) {

		System.out.println("PocketFiles benchmark");
		System.out.println("=====================");
		System.out.println(
				"PocketFiles version: "
						+ pocketFilesVersion);

		System.out.println();
		System.out.println("Configuration");
		System.out.println("-------------");
		System.out.println("Run ID: " + config.runId());
		System.out.println("Mode: " + config.mode());
		System.out.println(
				"File count: "
						+ config.fileCount());
		System.out.println(
				"File size: "
						+ config.fileSizeBytes()
						+ " bytes");
		System.out.println(
				"Read operations: "
						+ config.readOperations());
		System.out.println(
				"Random seed: "
						+ config.randomSeed());
		System.out.println(
				"Storage directory: "
						+ config.storageDirectory());
		System.out.println(
				"Report directory: "
						+ config.reportDirectory());

		System.out.println();
		System.out.println("Running benchmark...");
	}

	/**
	 * Prints the completed or failed benchmark report.
	 */
	private static void printReport(
			BenchmarkReport report) {

		System.out.println();
		System.out.println("Result");
		System.out.println("------");
		System.out.println(
				"Status: " + report.status());

		System.out.printf(
				"Total duration: %.3f s%n",
				report.totalDurationNanos()
						/ 1_000_000_000.0);

		printOperationStatistics(
				"Write statistics",
				report.writeStatistics());

		printOperationStatistics(
				"Read statistics",
				report.readStatistics());

		printStorageStatistics(
				report.storageStatistics());

		if (report.failure() != null) {
			System.out.println();
			System.out.println("Failure");
			System.out.println("-------");
			System.out.println(
					"Type: "
							+ report
									.failure()
									.exceptionType());
			System.out.println(
					"Message: "
							+ report
									.failure()
									.message());
		}
	}

	/**
	 * Prints statistics for one operation type.
	 */
	private static void printOperationStatistics(
			String title,
			OperationStatistics statistics) {

		System.out.println();
		System.out.println(title);
		System.out.println(
				"-".repeat(title.length()));

		System.out.println(
				"Operations: "
						+ statistics.completedOperations()
						+ " / "
						+ statistics.plannedOperations());

		System.out.printf(
				"Duration: %.3f s%n",
				statistics.totalDurationNanos()
						/ 1_000_000_000.0);

		System.out.printf(
				"Operations per second: %.2f%n",
				statistics.operationsPerSecond());

		System.out.printf(
				"Average latency: %.3f ms%n",
				toMilliseconds(
						statistics.averageLatencyNanos()));

		System.out.printf(
				"Minimum latency: %.3f ms%n",
				toMilliseconds(
						statistics.minimumLatencyNanos()));

		System.out.printf(
				"Maximum latency: %.3f ms%n",
				toMilliseconds(
						statistics.maximumLatencyNanos()));

		System.out.printf(
				"P50 latency: %.3f ms%n",
				toMilliseconds(
						statistics.p50LatencyNanos()));

		System.out.printf(
				"P95 latency: %.3f ms%n",
				toMilliseconds(
						statistics.p95LatencyNanos()));

		System.out.printf(
				"P99 latency: %.3f ms%n",
				toMilliseconds(
						statistics.p99LatencyNanos()));

		System.out.printf(
				"Throughput: %.2f MiB/s%n",
				statistics.throughputBytesPerSecond()
						/ BYTES_PER_MEBIBYTE);
	}

	/**
	 * Prints final storage statistics.
	 */
	private static void printStorageStatistics(
			StorageStatistics statistics) {

		System.out.println();
		System.out.println("Storage statistics");
		System.out.println("------------------");

		System.out.println(
				"Physical files: "
						+ statistics.physicalFileCount());

		System.out.println(
				"File usages: "
						+ statistics.fileUsageCount());

		System.out.println(
				"Stored files: "
						+ statistics.storedFileCount());

		System.out.printf(
				"Logical content size: %.2f MiB%n",
				statistics.logicalContentSizeBytes()
						/ BYTES_PER_MEBIBYTE);

		System.out.printf(
				"Database size: %.2f MiB%n",
				statistics.databaseSizeBytes()
						/ BYTES_PER_MEBIBYTE);

		System.out.printf(
				"Total storage size: %.2f MiB%n",
				statistics.totalStorageSizeBytes()
						/ BYTES_PER_MEBIBYTE);

		System.out.println(
				"Directories: "
						+ statistics.directoryCount());

		System.out.println(
				"Leaf directories: "
						+ statistics.leafDirectoryCount());

		System.out.println(
				"Maximum files in one directory: "
						+ statistics
								.maximumFilesInOneDirectory());

		System.out.printf(
				"Average files per leaf directory: %.2f%n",
				statistics
						.averageFilesPerLeafDirectory());
	}

	/**
	 * Converts nanosecond timings for the human-readable benchmark report.
	 */
	private static double toMilliseconds(
			double nanoseconds) {

		return nanoseconds
				/ NANOS_PER_MILLISECOND;
	}
}
