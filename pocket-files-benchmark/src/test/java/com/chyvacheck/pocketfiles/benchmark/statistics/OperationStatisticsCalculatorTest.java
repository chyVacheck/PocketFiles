/**
 * @file OperationStatisticsCalculatorTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of OperationStatisticsCalculator.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.statistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.chyvacheck.pocketfiles.benchmark.result.OperationStatistics;

class OperationStatisticsCalculatorTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long MILLION = 1_000_000L;

	/**
	 * ? === === === Fields === === ===
	 */

	private final OperationStatisticsCalculator calculator = new OperationStatisticsCalculator();

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCalculateOperationStatistics() {
		long[] latenciesNanos = {
				1 * MILLION,
				2 * MILLION,
				3 * MILLION,
				4 * MILLION,
				100 * MILLION
		};

		OperationStatistics statistics = this.calculator.calculate(
				5,
				5,
				200 * MILLION,
				latenciesNanos,
				5_120);

		assertEquals(5, statistics.plannedOperations());
		assertEquals(5, statistics.completedOperations());
		assertEquals(
				200 * MILLION,
				statistics.totalDurationNanos());

		assertEquals(
				25.0,
				statistics.operationsPerSecond(),
				0.001);

		assertEquals(
				22 * MILLION,
				statistics.averageLatencyNanos(),
				0.001);

		assertEquals(
				1 * MILLION,
				statistics.minimumLatencyNanos());

		assertEquals(
				100 * MILLION,
				statistics.maximumLatencyNanos());

		assertEquals(
				3 * MILLION,
				statistics.p50LatencyNanos());

		assertEquals(
				100 * MILLION,
				statistics.p95LatencyNanos());

		assertEquals(
				100 * MILLION,
				statistics.p99LatencyNanos());

		assertEquals(
				5_120,
				statistics.totalBytesProcessed());

		assertEquals(
				25_600.0,
				statistics.throughputBytesPerSecond(),
				0.001);
	}

	@Test
	void shouldCalculatePartialOperationStatistics() {
		long[] latenciesNanos = {
				2 * MILLION,
				4 * MILLION,
				6 * MILLION
		};

		OperationStatistics statistics = this.calculator.calculate(
				10,
				3,
				15 * MILLION,
				latenciesNanos,
				300);

		assertEquals(10, statistics.plannedOperations());
		assertEquals(3, statistics.completedOperations());

		assertEquals(
				200.0,
				statistics.operationsPerSecond(),
				0.001);

		assertEquals(
				4 * MILLION,
				statistics.averageLatencyNanos(),
				0.001);

		assertEquals(
				4 * MILLION,
				statistics.p50LatencyNanos());

		assertEquals(
				6 * MILLION,
				statistics.p95LatencyNanos());

		assertEquals(
				6 * MILLION,
				statistics.p99LatencyNanos());
	}

	@Test
	void shouldReturnEmptyStatisticsWhenNothingWasCompleted() {
		OperationStatistics statistics = this.calculator.calculate(
				100,
				0,
				5 * MILLION,
				new long[0],
				0);

		assertEquals(100, statistics.plannedOperations());
		assertEquals(0, statistics.completedOperations());
		assertEquals(
				5 * MILLION,
				statistics.totalDurationNanos());

		assertEquals(0, statistics.operationsPerSecond());
		assertEquals(0, statistics.averageLatencyNanos());
		assertEquals(0, statistics.minimumLatencyNanos());
		assertEquals(0, statistics.maximumLatencyNanos());
		assertEquals(0, statistics.p50LatencyNanos());
		assertEquals(0, statistics.p95LatencyNanos());
		assertEquals(0, statistics.p99LatencyNanos());
		assertEquals(0, statistics.totalBytesProcessed());
		assertEquals(0, statistics.throughputBytesPerSecond());
	}

	@Test
	void shouldRejectLatencyCountDifferentFromCompletedOperations() {
		long[] latenciesNanos = {
				1 * MILLION,
				2 * MILLION
		};

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> this.calculator.calculate(
						10,
						3,
						10 * MILLION,
						latenciesNanos,
						100));

		assertEquals(
				"latenciesNanos length must equal completedOperations",
				exception.getMessage());
	}

	@Test
	void shouldRejectNegativeLatency() {
		long[] latenciesNanos = {
				1 * MILLION,
				-1
		};

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> this.calculator.calculate(
						2,
						2,
						10 * MILLION,
						latenciesNanos,
						100));

		assertEquals(
				"latenciesNanos must not contain negative values",
				exception.getMessage());
	}

	@Test
	void shouldRejectZeroDurationWhenOperationsWereCompleted() {
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> this.calculator.calculate(
						1,
						1,
						0,
						new long[] { 1 },
						1));

		assertEquals(
				"totalDurationNanos must be greater than zero "
						+ "when operations were completed",
				exception.getMessage());
	}
}
