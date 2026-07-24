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
