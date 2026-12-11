/**
 * @file StorageStatistics.java
 * @module pocket-files-benchmark
 * @description Describes stored bytes and directory usage after a benchmark.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.result;

/**
 * Describes the storage state after a benchmark run.
 *
 * @param physicalFileCount            number of physical file metadata records
 * @param fileUsageCount               number of file usage metadata records
 * @param logicalContentSizeBytes      total logical size of physical content
 * @param databaseSizeBytes            SQLite database size
 * @param totalStorageSizeBytes        complete benchmark storage size
 * @param storedFileCount              number of regular files in storage
 * @param directoryCount               total number of storage directories
 * @param leafDirectoryCount           number of directories containing files
 * @param maximumFilesInOneDirectory   maximum files found in one directory
 * @param averageFilesPerLeafDirectory average files per non-empty directory
 */
public record StorageStatistics(
		long physicalFileCount,
		long fileUsageCount,
		long logicalContentSizeBytes,
		long databaseSizeBytes,
		long totalStorageSizeBytes,
		long storedFileCount,
		long directoryCount,
		long leafDirectoryCount,
		long maximumFilesInOneDirectory,
		double averageFilesPerLeafDirectory) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates storage statistics.
	 */
	public StorageStatistics {
		if (physicalFileCount < 0
				|| fileUsageCount < 0
				|| logicalContentSizeBytes < 0
				|| databaseSizeBytes < 0
				|| totalStorageSizeBytes < 0
				|| storedFileCount < 0
				|| directoryCount < 0
				|| leafDirectoryCount < 0
				|| maximumFilesInOneDirectory < 0
				|| averageFilesPerLeafDirectory < 0) {

			throw new IllegalArgumentException(
					"Storage statistics must not contain negative values");
		}

		if (leafDirectoryCount > directoryCount) {
			throw new IllegalArgumentException(
					"leafDirectoryCount must not exceed directoryCount");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates empty storage statistics.
	 *
	 * @return empty storage statistics
	 */
	public static StorageStatistics empty() {
		return new StorageStatistics(
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0,
				0);
	}
}
