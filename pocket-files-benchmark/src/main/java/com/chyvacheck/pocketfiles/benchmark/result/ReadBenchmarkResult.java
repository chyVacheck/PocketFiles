/**
 * @file ReadBenchmarkResult.java
 * @module pocket-files-benchmark
 * @description Holds the measured outcomes of a read benchmark.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

import java.util.Objects;

/**
 * Result of the PocketFiles read benchmark stage.
 *
 * @param statistics aggregated read operation statistics
 */
public record ReadBenchmarkResult(
		OperationStatistics statistics) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates the read benchmark result.
	 */
	public ReadBenchmarkResult {
		Objects.requireNonNull(
				statistics,
				"statistics must not be null");
	}
}
