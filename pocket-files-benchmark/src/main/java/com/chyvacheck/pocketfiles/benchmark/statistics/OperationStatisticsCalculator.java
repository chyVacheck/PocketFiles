/**
 * @file OperationStatisticsCalculator.java
 * @module pocket-files-benchmark
 * @description Computes latency statistics from measured operations.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.statistics;

import java.util.Arrays;
import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;

/**
 * Calculates aggregated statistics for one benchmark operation type.
 */
public final class OperationStatisticsCalculator {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final double NANOS_PER_SECOND = 1_000_000_000.0;

	private static final double P50 = 0.50;

	private static final double P95 = 0.95;

	private static final double P99 = 0.99;

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Calculates operation statistics from recorded latencies.
	 *
	 * <p>
	 * Operations per second and throughput are calculated using the total
	 * wall-clock duration of the benchmark stage. Average and percentile
	 * latencies are calculated using individual operation measurements.
	 *
	 * @param plannedOperations   configured number of operations
	 * @param completedOperations successfully completed operations
	 * @param totalDurationNanos  total wall-clock duration in nanoseconds
	 * @param latenciesNanos      individual operation latencies in nanoseconds
	 * @param totalBytesProcessed total number of processed content bytes
	 * @return calculated operation statistics
	 * @throws NullPointerException     if {@code latenciesNanos} is null
	 * @throws IllegalArgumentException if supplied values are inconsistent
	 */
	public OperationStatistics calculate(
			long plannedOperations,
			long completedOperations,
			long totalDurationNanos,
			long[] latenciesNanos,
			long totalBytesProcessed) {

		Objects.requireNonNull(
				latenciesNanos,
				"latenciesNanos must not be null");

		validateArguments(
				plannedOperations,
				completedOperations,
				totalDurationNanos,
				latenciesNanos,
				totalBytesProcessed);

		if (completedOperations == 0) {
			return new OperationStatistics(
					plannedOperations,
					0,
					totalDurationNanos,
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

		long[] sortedLatencies = latenciesNanos.clone();

		double totalLatencyNanos = 0;

		for (long latencyNanos : sortedLatencies) {
			if (latencyNanos < 0) {
				throw new IllegalArgumentException(
						"latenciesNanos must not contain negative values");
			}

			totalLatencyNanos += latencyNanos;
		}

		Arrays.sort(sortedLatencies);

		double durationSeconds = totalDurationNanos / NANOS_PER_SECOND;

		double operationsPerSecond = completedOperations / durationSeconds;

		double averageLatencyNanos = totalLatencyNanos / completedOperations;

		double throughputBytesPerSecond = totalBytesProcessed / durationSeconds;

		return new OperationStatistics(
				plannedOperations,
				completedOperations,
				totalDurationNanos,
				operationsPerSecond,
				averageLatencyNanos,
				sortedLatencies[0],
				sortedLatencies[sortedLatencies.length - 1],
				percentile(sortedLatencies, P50),
				percentile(sortedLatencies, P95),
				percentile(sortedLatencies, P99),
				totalBytesProcessed,
				throughputBytesPerSecond);
	}

	/**
	 * Validates calculator input.
	 *
	 * @param plannedOperations   configured number of operations
	 * @param completedOperations completed number of operations
	 * @param totalDurationNanos  total stage duration
	 * @param latenciesNanos      recorded operation latencies
	 * @param totalBytesProcessed processed content bytes
	 */
	private void validateArguments(
			long plannedOperations,
			long completedOperations,
			long totalDurationNanos,
			long[] latenciesNanos,
			long totalBytesProcessed) {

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

		if (latenciesNanos.length != completedOperations) {
			throw new IllegalArgumentException(
					"latenciesNanos length must equal completedOperations");
		}

		if (totalDurationNanos < 0) {
			throw new IllegalArgumentException(
					"totalDurationNanos must not be negative");
		}

		if (completedOperations > 0
				&& totalDurationNanos == 0) {

			throw new IllegalArgumentException(
					"totalDurationNanos must be greater than zero "
							+ "when operations were completed");
		}

		if (totalBytesProcessed < 0) {
			throw new IllegalArgumentException(
					"totalBytesProcessed must not be negative");
		}

		if (completedOperations == 0
				&& totalBytesProcessed > 0) {

			throw new IllegalArgumentException(
					"totalBytesProcessed must be zero "
							+ "when no operations were completed");
		}
	}

	/**
	 * Calculates a percentile using the nearest-rank method.
	 *
	 * @param sortedValues sorted latency values
	 * @param percentile   percentile between zero and one
	 * @return percentile latency
	 */
	private long percentile(
			long[] sortedValues,
			double percentile) {

		int index = (int) Math.ceil(
				percentile * sortedValues.length)
				- 1;

		return sortedValues[index];
	}
}
