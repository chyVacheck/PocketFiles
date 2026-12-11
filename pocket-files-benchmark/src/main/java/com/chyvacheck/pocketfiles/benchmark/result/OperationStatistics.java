/**
 * @file OperationStatistics.java
 * @module pocket-files-benchmark
 * @description Represents latency summaries for completed benchmark operations.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

/**
 * Aggregated performance statistics for one benchmark operation type.
 *
 * @param plannedOperations        configured number of operations
 * @param completedOperations      successfully completed operations
 * @param totalDurationNanos       total operation duration in nanoseconds
 * @param operationsPerSecond      completed operations per second
 * @param averageLatencyNanos      average operation latency in nanoseconds
 * @param minimumLatencyNanos      minimum operation latency in nanoseconds
 * @param maximumLatencyNanos      maximum operation latency in nanoseconds
 * @param p50LatencyNanos          50th percentile latency in nanoseconds
 * @param p95LatencyNanos          95th percentile latency in nanoseconds
 * @param p99LatencyNanos          99th percentile latency in nanoseconds
 * @param totalBytesProcessed      total number of processed content bytes
 * @param throughputBytesPerSecond processed content bytes per second
 */
public record OperationStatistics(
		long plannedOperations,
		long completedOperations,
		long totalDurationNanos,
		double operationsPerSecond,
		double averageLatencyNanos,
		long minimumLatencyNanos,
		long maximumLatencyNanos,
		long p50LatencyNanos,
		long p95LatencyNanos,
		long p99LatencyNanos,
		long totalBytesProcessed,
		double throughputBytesPerSecond) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates aggregated operation statistics.
	 */
	public OperationStatistics {
		if (plannedOperations < 0) {
			throw new IllegalArgumentException(
					"plannedOperations must not be negative");
		}

		if (completedOperations < 0) {
			throw new IllegalArgumentException(
					"completedOperations must not be negative");
		}

		if (completedOperations > plannedOperations) {
			throw new IllegalArgumentException(
					"completedOperations must not exceed plannedOperations");
		}

		if (totalDurationNanos < 0) {
			throw new IllegalArgumentException(
					"totalDurationNanos must not be negative");
		}

		if (operationsPerSecond < 0) {
			throw new IllegalArgumentException(
					"operationsPerSecond must not be negative");
		}

		if (averageLatencyNanos < 0) {
			throw new IllegalArgumentException(
					"averageLatencyNanos must not be negative");
		}

		if (minimumLatencyNanos < 0
				|| maximumLatencyNanos < 0
				|| p50LatencyNanos < 0
				|| p95LatencyNanos < 0
				|| p99LatencyNanos < 0) {

			throw new IllegalArgumentException(
					"latency values must not be negative");
		}

		if (minimumLatencyNanos > maximumLatencyNanos) {
			throw new IllegalArgumentException(
					"minimumLatencyNanos must not exceed maximumLatencyNanos");
		}

		if (totalBytesProcessed < 0) {
			throw new IllegalArgumentException(
					"totalBytesProcessed must not be negative");
		}

		if (throughputBytesPerSecond < 0) {
			throw new IllegalArgumentException(
					"throughputBytesPerSecond must not be negative");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates empty statistics for a benchmark stage that was not executed.
	 *
	 * @param plannedOperations configured number of operations
	 * @return empty operation statistics
	 */
	public static OperationStatistics empty(
			long plannedOperations) {

		return new OperationStatistics(
				plannedOperations,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0);
	}
}
