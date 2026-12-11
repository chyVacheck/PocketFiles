/**
 * @file BenchmarkFailure.java
 * @module pocket-files-benchmark
 * @description Describes an operation that failed during a benchmark run.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

import java.util.Objects;

/**
 * Describes an error that interrupted a benchmark run.
 *
 * @param exceptionType fully qualified exception class name
 * @param message       exception message
 * @param stackTrace    formatted exception stack trace
 */
public record BenchmarkFailure(
		String exceptionType,
		String message,
		String stackTrace) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates and normalizes failure information.
	 */
	public BenchmarkFailure {
		Objects.requireNonNull(
				exceptionType,
				"exceptionType must not be null");
		Objects.requireNonNull(
				message,
				"message must not be null");
		Objects.requireNonNull(
				stackTrace,
				"stackTrace must not be null");

		exceptionType = exceptionType.trim();
		message = message.trim();

		if (exceptionType.isBlank()) {
			throw new IllegalArgumentException(
					"exceptionType must not be blank");
		}
	}
}
