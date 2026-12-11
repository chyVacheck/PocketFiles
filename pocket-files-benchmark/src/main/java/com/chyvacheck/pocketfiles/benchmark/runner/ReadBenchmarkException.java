/**
 * @file ReadBenchmarkException.java
 * @module pocket-files-benchmark
 * @description Reports a read benchmark failure with partial results.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.result.ReadBenchmarkResult;

/**
 * Signals that the read benchmark stopped before completing all operations.
 *
 * <p>
 * The exception contains statistics collected before the failure.
 */
public final class ReadBenchmarkException extends Exception {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long serialVersionUID = 1L;

	/**
	 * ? === === === Fields === === ===
	 */

	private final ReadBenchmarkResult partialResult;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a read benchmark exception.
	 *
	 * @param message       failure description
	 * @param partialResult partial benchmark result
	 * @param cause         original failure
	 */
	public ReadBenchmarkException(
			String message,
			ReadBenchmarkResult partialResult,
			Throwable cause) {

		super(message, cause);

		this.partialResult = Objects.requireNonNull(
				partialResult,
				"partialResult must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns statistics collected before the failure.
	 *
	 * @return partial read benchmark result
	 */
	public ReadBenchmarkResult partialResult() {
		return this.partialResult;
	}
}
