/**
 * @file BenchmarkStatus.java
 * @module pocket-files-benchmark
 * @description Names the possible outcomes of a benchmark run.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

/**
 * Describes the final status of a benchmark run.
 */
public enum BenchmarkStatus {

	/**
	 * The benchmark completed all configured operations successfully.
	 */
	COMPLETED,

	/**
	 * The benchmark stopped because an error occurred.
	 */
	FAILED
}
