/**
 * @file WriteBenchmarkResult.java
 * @module pocket-files-benchmark
 * @description Holds the measured outcomes of a write benchmark.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Result of the PocketFiles write benchmark stage.
 *
 * @param statistics     aggregated write operation statistics
 * @param fileUsageUuids UUIDs of successfully created file usages
 */
public record WriteBenchmarkResult(
		OperationStatistics statistics,
		List<UUID> fileUsageUuids) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates and protects the write benchmark result.
	 */
	public WriteBenchmarkResult {
		Objects.requireNonNull(
				statistics,
				"statistics must not be null");

		Objects.requireNonNull(
				fileUsageUuids,
				"fileUsageUuids must not be null");

		// Prevent callers from modifying the stored benchmark result.
		fileUsageUuids = List.copyOf(fileUsageUuids);

		if (fileUsageUuids.size() != statistics.completedOperations()) {

			throw new IllegalArgumentException(
					"fileUsageUuids size must equal "
							+ "completedOperations");
		}
	}
}
