/**
 * @file BenchmarkEnvironment.java
 * @module pocket-files-benchmark
 * @description Captures the runtime and system information used in benchmark reports.
 * @author chyVacheck
 * @since 0.2.0
 */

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
 * @param filesystemName        filesystem storage name
 * @param filesystemType        filesystem type used by benchmark storage
 * @param totalDiskSpaceBytes   total filesystem capacity
 * @param usableDiskSpaceBytes  filesystem space available to the current user
 */
public record BenchmarkEnvironment(
		String javaVersion,
		String javaVendor,
		String osName,
		String osVersion,
		String architecture,
		int availableProcessors,
		long maximumJvmMemoryBytes,
		String filesystemName,
		String filesystemType,
		long totalDiskSpaceBytes,
		long usableDiskSpaceBytes) {

	/**
	 * ? === === === Constructors === === ===
	 */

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
				filesystemName,
				"filesystemName must not be null");
		Objects.requireNonNull(
				filesystemType,
				"filesystemType must not be null");

		javaVersion = normalize(javaVersion);
		javaVendor = normalize(javaVendor);
		osName = normalize(osName);
		osVersion = normalize(osVersion);
		architecture = normalize(architecture);
		filesystemName = normalize(filesystemName);
		filesystemType = normalize(filesystemType);

		if (availableProcessors <= 0) {
			throw new IllegalArgumentException(
					"availableProcessors must be greater than zero");
		}

		if (maximumJvmMemoryBytes <= 0) {
			throw new IllegalArgumentException(
					"maximumJvmMemoryBytes must be greater than zero");
		}

		if (totalDiskSpaceBytes < 0) {
			throw new IllegalArgumentException(
					"totalDiskSpaceBytes must not be negative");
		}

		if (usableDiskSpaceBytes < 0) {
			throw new IllegalArgumentException(
					"usableDiskSpaceBytes must not be negative");
		}

		if (usableDiskSpaceBytes > totalDiskSpaceBytes) {
			throw new IllegalArgumentException(
					"usableDiskSpaceBytes must not exceed totalDiskSpaceBytes");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Normalizes environment values before they are stored in the benchmark report.
	 */
	private static String normalize(String value) {
		String normalized = value.trim();

		return normalized.isEmpty()
				? "unknown"
				: normalized;
	}
}
