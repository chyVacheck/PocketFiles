package com.chyvacheck.pocketfiles.benchmark.config;

import java.util.Locale;

/**
 * Defines how benchmark file content is generated.
 */
public enum BenchmarkMode {

	/**
	 * Every save operation receives unique file content.
	 */
	UNIQUE,

	/**
	 * Every save operation receives the same file content.
	 */
	DUPLICATE;

	/**
	 * Parses a benchmark mode from a command-line value.
	 *
	 * @param value command-line mode value
	 * @return parsed benchmark mode
	 * @throws IllegalArgumentException if the value is unsupported
	 */
	public static BenchmarkMode fromValue(String value) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(
					"Benchmark mode must not be blank");
		}

		return switch (value.trim().toLowerCase(Locale.ROOT)) {
			case "unique" -> UNIQUE;
			case "duplicate" -> DUPLICATE;

			default -> throw new IllegalArgumentException(
					"Unsupported benchmark mode: "
							+ value
							+ ". Supported values: unique, duplicate");
		};
	}
}
