/**
 * @file BenchmarkConfig.java
 * @module pocket-files-benchmark
 * @description Defines benchmark inputs, workload options and output paths.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.config;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable configuration of one PocketFiles benchmark run.
 *
 * @param runId            unique benchmark run identifier
 * @param mode             benchmark content generation mode
 * @param fileCount        number of save operations
 * @param fileSizeBytes    generated file size in bytes
 * @param readOperations   number of random read operations
 * @param randomSeed       seed used for deterministic random operations
 * @param storageDirectory directory containing benchmark storage data
 * @param reportDirectory  directory containing generated reports
 */
public record BenchmarkConfig(
		String runId,
		BenchmarkMode mode,
		int fileCount,
		int fileSizeBytes,
		int readOperations,
		long randomSeed,
		Path storageDirectory,
		Path reportDirectory) {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int DEFAULT_FILE_COUNT = 10_000;

	private static final int DEFAULT_FILE_SIZE_BYTES = 4 * 1024;

	private static final int DEFAULT_READ_OPERATIONS = 1_000;

	private static final long DEFAULT_RANDOM_SEED = 42L;

	private static final Set<String> SUPPORTED_ARGUMENTS = Set.of(
			"run-id",
			"mode",
			"files",
			"size",
			"reads",
			"seed",
			"storage",
			"reports");

	private static final DateTimeFormatter RUN_ID_TIME_FORMATTER = DateTimeFormatter
			.ofPattern("yyyyMMdd-HHmmss-SSS")
			.withZone(ZoneOffset.UTC);

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates and normalizes benchmark configuration.
	 */
	public BenchmarkConfig {
		Objects.requireNonNull(runId, "runId must not be null");
		Objects.requireNonNull(mode, "mode must not be null");
		Objects.requireNonNull(
				storageDirectory,
				"storageDirectory must not be null");
		Objects.requireNonNull(
				reportDirectory,
				"reportDirectory must not be null");

		runId = runId.trim();
		storageDirectory = storageDirectory
				.toAbsolutePath()
				.normalize();
		reportDirectory = reportDirectory
				.toAbsolutePath()
				.normalize();

		if (runId.isBlank()) {
			throw new IllegalArgumentException(
					"runId must not be blank");
		}

		if (fileCount <= 0) {
			throw new IllegalArgumentException(
					"files must be greater than zero");
		}

		if (fileSizeBytes < Long.BYTES) {
			throw new IllegalArgumentException(
					"size must be at least "
							+ Long.BYTES
							+ " bytes");
		}

		if (readOperations < 0) {
			throw new IllegalArgumentException(
					"reads must not be negative");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates benchmark configuration from command-line arguments.
	 *
	 * <p>
	 * Arguments must use the {@code --name=value} format.
	 *
	 * @param arguments command-line arguments
	 * @return parsed benchmark configuration
	 */
	public static BenchmarkConfig fromArguments(
			String[] arguments) {

		Objects.requireNonNull(
				arguments,
				"arguments must not be null");

		Map<String, String> values = parseArguments(arguments);

		BenchmarkMode mode = BenchmarkMode.fromValue(
				values.getOrDefault(
						"mode",
						"unique"));

		int fileCount = parseInteger(
				values,
				"files",
				DEFAULT_FILE_COUNT);

		int fileSizeBytes = parseInteger(
				values,
				"size",
				DEFAULT_FILE_SIZE_BYTES);

		int readOperations = parseInteger(
				values,
				"reads",
				DEFAULT_READ_OPERATIONS);

		long randomSeed = parseLong(
				values,
				"seed",
				DEFAULT_RANDOM_SEED);

		String runId = values.getOrDefault(
				"run-id",
				createRunId(
						mode,
						fileCount,
						fileSizeBytes));

		Path storageDirectory = resolvePath(
				values,
				"storage",
				Path.of(
						"build",
						"benchmark-data",
						runId,
						"storage"));

		Path reportDirectory = resolvePath(
				values,
				"reports",
				Path.of(
						"build",
						"reports",
						"pocket-files-benchmark",
						runId));

		return new BenchmarkConfig(
				runId,
				mode,
				fileCount,
				fileSizeBytes,
				readOperations,
				randomSeed,
				storageDirectory,
				reportDirectory);
	}

	/**
	 * Parses command-line arguments using the {@code --name=value} format.
	 */
	private static Map<String, String> parseArguments(
			String[] arguments) {

		Map<String, String> values = new HashMap<>();

		for (String argument : arguments) {
			if (argument == null
					|| !argument.startsWith("--")
					|| !argument.contains("=")) {

				throw new IllegalArgumentException(
						"Invalid argument: "
								+ argument
								+ ". Expected --name=value");
			}

			int separatorIndex = argument.indexOf('=');

			String key = argument
					.substring(2, separatorIndex)
					.trim();

			String value = argument
					.substring(separatorIndex + 1)
					.trim();

			if (key.isBlank()) {
				throw new IllegalArgumentException(
						"Argument name must not be blank");
			}

			if (value.isBlank()) {
				throw new IllegalArgumentException(
						"Argument value must not be blank: "
								+ key);
			}

			if (!SUPPORTED_ARGUMENTS.contains(key)) {
				throw new IllegalArgumentException(
						"Unsupported argument: --" + key);
			}

			if (values.putIfAbsent(key, value) != null) {
				throw new IllegalArgumentException(
						"Argument was provided more than once: --"
								+ key);
			}
		}

		return values;
	}

	/**
	 * Reads an integer benchmark option or uses its configured default.
	 */
	private static int parseInteger(
			Map<String, String> values,
			String key,
			int defaultValue) {

		String value = values.get(key);

		if (value == null) {
			return defaultValue;
		}

		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException(
					"Argument --"
							+ key
							+ " must be a valid integer: "
							+ value,
					exception);
		}
	}

	/**
	 * Reads a long benchmark option or uses its configured default.
	 */
	private static long parseLong(
			Map<String, String> values,
			String key,
			long defaultValue) {

		String value = values.get(key);

		if (value == null) {
			return defaultValue;
		}

		try {
			return Long.parseLong(value);
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException(
					"Argument --"
							+ key
							+ " must be a valid long: "
							+ value,
					exception);
		}
	}

	/**
	 * Resolves a configured benchmark path, falling back to the default when absent.
	 */
	private static Path resolvePath(
			Map<String, String> values,
			String key,
			Path defaultPath) {

		String value = values.get(key);

		if (value == null) {
			return defaultPath;
		}

		return Path.of(value);
	}

	/**
	 * Builds the identifier used to distinguish benchmark output for each run.
	 */
	private static String createRunId(
			BenchmarkMode mode,
			int fileCount,
			int fileSizeBytes) {

		String timestamp = RUN_ID_TIME_FORMATTER.format(Instant.now());

		return String.format(
				"%s-%s-%d-files-%d-bytes",
				timestamp,
				mode.name().toLowerCase(),
				fileCount,
				fileSizeBytes);
	}
}
