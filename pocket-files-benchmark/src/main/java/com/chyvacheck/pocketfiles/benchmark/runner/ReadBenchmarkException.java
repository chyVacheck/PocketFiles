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

	private static final long serialVersionUID = 1L;

	private final ReadBenchmarkResult partialResult;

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
	 * Returns statistics collected before the failure.
	 *
	 * @return partial read benchmark result
	 */
	public ReadBenchmarkResult partialResult() {
		return this.partialResult;
	}
}
