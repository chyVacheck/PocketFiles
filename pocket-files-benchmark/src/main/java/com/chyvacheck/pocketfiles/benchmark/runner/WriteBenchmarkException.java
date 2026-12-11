/**
 * @file WriteBenchmarkException.java
 * @module pocket-files-benchmark
 * @description Reports a write benchmark failure with partial results.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.runner;

import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.result.WriteBenchmarkResult;

/**
 * Signals that the write benchmark stopped before completing all operations.
 *
 * <p>
 * The exception contains partial statistics and UUIDs for all operations that
 * completed successfully before the failure.
 */
public final class WriteBenchmarkException extends Exception {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long serialVersionUID = 1L;

	/**
	 * ? === === === Fields === === ===
	 */

	private final WriteBenchmarkResult partialResult;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a write benchmark exception.
	 *
	 * @param message       failure description
	 * @param partialResult partial benchmark result
	 * @param cause         original failure
	 */
	public WriteBenchmarkException(
			String message,
			WriteBenchmarkResult partialResult,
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
	 * @return partial write benchmark result
	 */
	public WriteBenchmarkResult partialResult() {
		return this.partialResult;
	}
}
