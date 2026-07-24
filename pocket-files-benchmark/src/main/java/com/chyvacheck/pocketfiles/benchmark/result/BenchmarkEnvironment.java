package com.chyvacheck.pocketfiles.benchmark.result;

import java.util.Objects;

/**
 * Describes the runtime environment in which a benchmark was executed.
 *
 * @param javaVersion           Java runtime version
 * @param javaVendor            Java runtime vendor
 * @param osName                operating system name
 * @param osVersion             operating system version
 * @param architecture          processor architecture
 * @param availableProcessors   number of processors available to the JVM
 * @param maximumJvmMemoryBytes maximum memory available to the JVM
 * @param filesystemType        filesystem type used by benchmark storage
 */
public record BenchmarkEnvironment(
		String javaVersion,
		String javaVendor,
		String osName,
		String osVersion,
		String architecture,
		int availableProcessors,
		long maximumJvmMemoryBytes,
		String filesystemType) {

	/**
	 * Validates benchmark environment information.
	 */
	public BenchmarkEnvironment {
		Objects.requireNonNull(
				javaVersion,
				"javaVersion must not be null");
		Objects.requireNonNull(
				javaVendor,
				"javaVendor must not be null");
		Objects.requireNonNull(
				osName,
				"osName must not be null");
		Objects.requireNonNull(
				osVersion,
				"osVersion must not be null");
		Objects.requireNonNull(
				architecture,
				"architecture must not be null");
		Objects.requireNonNull(
				filesystemType,
				"filesystemType must not be null");

		if (availableProcessors <= 0) {
			throw new IllegalArgumentException(
					"availableProcessors must be greater than zero");
		}

		if (maximumJvmMemoryBytes < 0) {
			throw new IllegalArgumentException(
					"maximumJvmMemoryBytes must not be negative");
		}
	}
}
