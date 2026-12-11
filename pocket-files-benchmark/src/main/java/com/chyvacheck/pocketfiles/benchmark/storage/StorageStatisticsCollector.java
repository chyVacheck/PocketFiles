/**
 * @file StorageStatisticsCollector.java
 * @module pocket-files-benchmark
 * @description Collects on-disk counts and sizes for a benchmark run.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import com.chyvacheck.pocketfiles.benchmark.result.StorageStatistics;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.DatabaseConnectionFactory;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;

/**
 * Collects metadata and filesystem statistics from PocketFiles storage.
 */
public final class StorageStatisticsCollector {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final String PHYSICAL_FILES_STATISTICS_SQL = """
			SELECT
			    COUNT(*) AS physical_file_count,
			    COALESCE(SUM(size_bytes), 0) AS logical_content_size_bytes
			FROM physical_files
			""";

	private static final String FILE_USAGE_COUNT_SQL = """
			SELECT COUNT(*) AS file_usage_count
			FROM file_usages
			""";

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Collects statistics for an initialized PocketFiles storage.
	 *
	 * @param storageDirectory PocketFiles base storage directory
	 * @return collected storage statistics
	 * @throws IOException  if filesystem statistics cannot be collected
	 * @throws SQLException if metadata statistics cannot be collected
	 */
	public StorageStatistics collect(
			Path storageDirectory)
			throws IOException, SQLException {

		Objects.requireNonNull(
				storageDirectory,
				"storageDirectory must not be null");

		Path normalizedStorageDirectory = storageDirectory
				.toAbsolutePath()
				.normalize();

		PocketFilesConfig pocketFilesConfig = PocketFilesConfig.builder()
				.baseDirectory(
						normalizedStorageDirectory)
				.build();

		StorageDirectories storageDirectories = new StorageDirectories(
				pocketFilesConfig);

		validateStorageDirectories(
				storageDirectories);

		MetadataStatistics metadataStatistics = collectMetadataStatistics(
				storageDirectories);

		DirectoryStatistics directoryStatistics = collectDirectoryStatistics(
				storageDirectories
						.getFilesDirectory());

		long databaseSizeBytes = Files.size(
				storageDirectories
						.getDatabasePath());

		long totalStorageSizeBytes = calculateTotalStorageSize(
				storageDirectories
						.getBaseDirectory());

		return new StorageStatistics(
				metadataStatistics.physicalFileCount(),
				metadataStatistics.fileUsageCount(),
				metadataStatistics.logicalContentSizeBytes(),
				databaseSizeBytes,
				totalStorageSizeBytes,
				directoryStatistics.storedFileCount(),
				directoryStatistics.directoryCount(),
				directoryStatistics.leafDirectoryCount(),
				directoryStatistics.maximumFilesInOneDirectory(),
				directoryStatistics.averageFilesPerLeafDirectory());
	}

	/**
	 * Verifies that the supplied directory contains initialized PocketFiles
	 * storage.
	 */
	private void validateStorageDirectories(
			StorageDirectories storageDirectories)
			throws IOException {

		Path baseDirectory = storageDirectories.getBaseDirectory();

		if (!Files.isDirectory(baseDirectory)) {
			throw new IOException(
					"PocketFiles storage directory does not exist: "
							+ baseDirectory);
		}

		Path filesDirectory = storageDirectories.getFilesDirectory();

		if (!Files.isDirectory(filesDirectory)) {
			throw new IOException(
					"PocketFiles files directory does not exist: "
							+ filesDirectory);
		}

		Path databasePath = storageDirectories.getDatabasePath();

		if (!Files.isRegularFile(databasePath)) {
			throw new IOException(
					"PocketFiles metadata database does not exist: "
							+ databasePath);
		}
	}

	/**
	 * Collects counts and logical size from SQLite metadata.
	 */
	private MetadataStatistics collectMetadataStatistics(
			StorageDirectories storageDirectories)
			throws SQLException {

		DatabaseConnectionFactory connectionFactory = new DatabaseConnectionFactory(
				storageDirectories.getDatabasePath());

		try (Connection connection = connectionFactory.createConnection()) {

			PhysicalFileStatistics physicalStatistics = collectPhysicalFileStatistics(
					connection);

			long fileUsageCount = collectFileUsageCount(
					connection);

			return new MetadataStatistics(
					physicalStatistics.physicalFileCount(),
					fileUsageCount,
					physicalStatistics.logicalContentSizeBytes());
		}
	}

	/**
	 * Collects statistics from the physical_files table.
	 */
	private PhysicalFileStatistics collectPhysicalFileStatistics(
			Connection connection)
			throws SQLException {

		try (Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery(
						PHYSICAL_FILES_STATISTICS_SQL)) {

			if (!resultSet.next()) {
				throw new SQLException(
						"Physical file statistics query returned no result");
			}

			return new PhysicalFileStatistics(
					resultSet.getLong(
							"physical_file_count"),
					resultSet.getLong(
							"logical_content_size_bytes"));
		}
	}

	/**
	 * Collects the number of logical file usages.
	 */
	private long collectFileUsageCount(
			Connection connection)
			throws SQLException {

		try (Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery(
						FILE_USAGE_COUNT_SQL)) {

			if (!resultSet.next()) {
				throw new SQLException(
						"File usage count query returned no result");
			}

			return resultSet.getLong(
					"file_usage_count");
		}
	}

	/**
	 * Collects directory distribution statistics from the files directory.
	 *
	 * <p>
	 * The directory count includes the {@code files} root directory. A leaf
	 * directory is a directory directly containing at least one regular file.
	 */
	private DirectoryStatistics collectDirectoryStatistics(
			Path filesDirectory)
			throws IOException {

		long storedFileCount = 0;
		long directoryCount = 0;

		Map<Path, Long> filesPerDirectory = new HashMap<>();

		try (Stream<Path> paths = Files.walk(filesDirectory)) {

			Iterator<Path> iterator = paths.iterator();

			while (iterator.hasNext()) {
				Path path = iterator.next();

				if (Files.isDirectory(path)) {
					directoryCount++;
					continue;
				}

				if (!Files.isRegularFile(path)) {
					continue;
				}

				storedFileCount++;

				Path parentDirectory = path.getParent();

				filesPerDirectory.merge(
						parentDirectory,
						1L,
						Long::sum);
			}
		}

		long leafDirectoryCount = filesPerDirectory.size();

		long maximumFilesInOneDirectory = filesPerDirectory
				.values()
				.stream()
				.mapToLong(Long::longValue)
				.max()
				.orElse(0);

		double averageFilesPerLeafDirectory = leafDirectoryCount == 0
				? 0
				: (double) storedFileCount
						/ leafDirectoryCount;

		return new DirectoryStatistics(
				storedFileCount,
				directoryCount,
				leafDirectoryCount,
				maximumFilesInOneDirectory,
				averageFilesPerLeafDirectory);
	}

	/**
	 * Calculates the combined size of all regular files in PocketFiles storage.
	 *
	 * <p>
	 * This includes physical files, SQLite metadata and any temporary or SQLite
	 * sidecar files that are present at collection time.
	 */
	private long calculateTotalStorageSize(
			Path baseDirectory)
			throws IOException {

		long totalSizeBytes = 0;

		try (Stream<Path> paths = Files.walk(baseDirectory)) {

			Iterator<Path> iterator = paths.iterator();

			while (iterator.hasNext()) {
				Path path = iterator.next();

				if (!Files.isRegularFile(path)) {
					continue;
				}

				totalSizeBytes = Math.addExact(
						totalSizeBytes,
						Files.size(path));
			}
		}

		return totalSizeBytes;
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * SQLite metadata statistics.
	 */
	private record MetadataStatistics(
			long physicalFileCount,
			long fileUsageCount,
			long logicalContentSizeBytes) {
	}

	/**
	 * Physical file table statistics.
	 */
	private record PhysicalFileStatistics(
			long physicalFileCount,
			long logicalContentSizeBytes) {
	}

	/**
	 * Physical directory distribution statistics.
	 */
	private record DirectoryStatistics(
			long storedFileCount,
			long directoryCount,
			long leafDirectoryCount,
			long maximumFilesInOneDirectory,
			double averageFilesPerLeafDirectory) {
	}
}
