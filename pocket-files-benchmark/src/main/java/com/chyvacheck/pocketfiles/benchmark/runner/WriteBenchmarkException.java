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

	private static final long serialVersionUID = 1L;

	private final WriteBenchmarkResult partialResult;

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
	 * Returns statistics collected before the failure.
	 *
	 * @return partial write benchmark result
	 */
	public WriteBenchmarkResult partialResult() {
		return this.partialResult;
	}
}
