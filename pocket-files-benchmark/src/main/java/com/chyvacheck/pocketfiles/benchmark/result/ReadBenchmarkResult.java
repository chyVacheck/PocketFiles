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
	 * Validates the read benchmark result.
	 */
	public ReadBenchmarkResult {
		Objects.requireNonNull(
				statistics,
				"statistics must not be null");
	}
}
