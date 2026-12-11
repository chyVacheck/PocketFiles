/**
 * @file BenchmarkFailureFactory.java
 * @module pocket-files-benchmark
 * @description Builds structured diagnostics for benchmark failures.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.failure;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkFailure;

/**
 * Creates report-friendly benchmark failure information from exceptions.
 */
public final class BenchmarkFailureFactory {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents construction of this utility class.
	 */
	private BenchmarkFailureFactory() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates benchmark failure information from the supplied throwable.
	 *
	 * @param throwable benchmark failure
	 * @return normalized benchmark failure information
	 */
	public static BenchmarkFailure from(
			Throwable throwable) {

		Objects.requireNonNull(
				throwable,
				"throwable must not be null");

		String message = throwable.getMessage();

		if (message == null) {
			message = "";
		}

		StringWriter stackTraceWriter = new StringWriter();

		try (PrintWriter printWriter = new PrintWriter(stackTraceWriter)) {

			throwable.printStackTrace(printWriter);
		}

		return new BenchmarkFailure(
				throwable.getClass().getName(),
				message,
				stackTraceWriter.toString());
	}
}
