/**
 * @file BenchmarkReport.java
 * @module pocket-files-benchmark
 * @description Combines benchmark configuration, results and failure details.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

import java.time.Instant;
import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;

/**
 * Complete result of one PocketFiles benchmark run.
 *
 * @param schemaVersion      report schema version
 * @param pocketFilesVersion tested PocketFiles Core version
 * @param status             final benchmark status
 * @param startedAt          benchmark start time
 * @param finishedAt         benchmark finish time
 * @param totalDurationNanos complete benchmark duration
 * @param environment        runtime environment
 * @param configuration      benchmark configuration
 * @param writeStatistics    write operation statistics
 * @param readStatistics     read operation statistics
 * @param storageStatistics  final storage statistics
 * @param failure            failure information, or {@code null} when completed
 */
public record BenchmarkReport(
		int schemaVersion,
		String pocketFilesVersion,
		BenchmarkStatus status,
		Instant startedAt,
		Instant finishedAt,
		long totalDurationNanos,
		BenchmarkEnvironment environment,
		BenchmarkConfig configuration,
		OperationStatistics writeStatistics,
		OperationStatistics readStatistics,
		StorageStatistics storageStatistics,
		BenchmarkFailure failure) {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Current machine-readable report schema version.
	 */
	public static final int CURRENT_SCHEMA_VERSION = 1;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates the complete benchmark report.
	 */
	public BenchmarkReport {
		Objects.requireNonNull(
				pocketFilesVersion,
				"pocketFilesVersion must not be null");
		Objects.requireNonNull(
				status,
				"status must not be null");
		Objects.requireNonNull(
				startedAt,
				"startedAt must not be null");
		Objects.requireNonNull(
				finishedAt,
				"finishedAt must not be null");
		Objects.requireNonNull(
				environment,
				"environment must not be null");
		Objects.requireNonNull(
				configuration,
				"configuration must not be null");
		Objects.requireNonNull(
				writeStatistics,
				"writeStatistics must not be null");
		Objects.requireNonNull(
				readStatistics,
				"readStatistics must not be null");
		Objects.requireNonNull(
				storageStatistics,
				"storageStatistics must not be null");

		pocketFilesVersion = pocketFilesVersion.trim();

		if (schemaVersion <= 0) {
			throw new IllegalArgumentException(
					"schemaVersion must be greater than zero");
		}

		if (pocketFilesVersion.isBlank()) {
			throw new IllegalArgumentException(
					"pocketFilesVersion must not be blank");
		}

		if (finishedAt.isBefore(startedAt)) {
			throw new IllegalArgumentException(
					"finishedAt must not be before startedAt");
		}

		if (totalDurationNanos < 0) {
			throw new IllegalArgumentException(
					"totalDurationNanos must not be negative");
		}

		if (status == BenchmarkStatus.COMPLETED
				&& failure != null) {

			throw new IllegalArgumentException(
					"Completed benchmark must not contain failure information");
		}

		if (status == BenchmarkStatus.FAILED
				&& failure == null) {

			throw new IllegalArgumentException(
					"Failed benchmark must contain failure information");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a successfully completed benchmark report.
	 *
	 * @param pocketFilesVersion tested PocketFiles version
	 * @param startedAt          benchmark start time
	 * @param finishedAt         benchmark finish time
	 * @param totalDurationNanos complete duration
	 * @param environment        runtime environment
	 * @param configuration      benchmark configuration
	 * @param writeStatistics    write statistics
	 * @param readStatistics     read statistics
	 * @param storageStatistics  storage statistics
	 * @return completed benchmark report
	 */
	public static BenchmarkReport completed(
			String pocketFilesVersion,
			Instant startedAt,
			Instant finishedAt,
			long totalDurationNanos,
			BenchmarkEnvironment environment,
			BenchmarkConfig configuration,
			OperationStatistics writeStatistics,
			OperationStatistics readStatistics,
			StorageStatistics storageStatistics) {

		return new BenchmarkReport(
				CURRENT_SCHEMA_VERSION,
				pocketFilesVersion,
				BenchmarkStatus.COMPLETED,
				startedAt,
				finishedAt,
				totalDurationNanos,
				environment,
				configuration,
				writeStatistics,
				readStatistics,
				storageStatistics,
				null);
	}

	/**
	 * Creates a failed benchmark report containing partial statistics.
	 *
	 * @param pocketFilesVersion tested PocketFiles version
	 * @param startedAt          benchmark start time
	 * @param finishedAt         benchmark finish time
	 * @param totalDurationNanos complete duration before failure
	 * @param environment        runtime environment
	 * @param configuration      benchmark configuration
	 * @param writeStatistics    partial write statistics
	 * @param readStatistics     partial read statistics
	 * @param storageStatistics  partial storage statistics
	 * @param failure            failure information
	 * @return failed benchmark report
	 */
	public static BenchmarkReport failed(
			String pocketFilesVersion,
			Instant startedAt,
			Instant finishedAt,
			long totalDurationNanos,
			BenchmarkEnvironment environment,
			BenchmarkConfig configuration,
			OperationStatistics writeStatistics,
			OperationStatistics readStatistics,
			StorageStatistics storageStatistics,
			BenchmarkFailure failure) {

		return new BenchmarkReport(
				CURRENT_SCHEMA_VERSION,
				pocketFilesVersion,
				BenchmarkStatus.FAILED,
				startedAt,
				finishedAt,
				totalDurationNanos,
				environment,
				configuration,
				writeStatistics,
				readStatistics,
				storageStatistics,
				failure);
	}
}
