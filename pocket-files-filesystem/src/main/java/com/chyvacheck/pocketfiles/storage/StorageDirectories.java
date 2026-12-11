/**
 * @file StorageDirectories.java
 * @module pocket-files-filesystem
 * @description Resolves filesystem directories and recorded storage locations.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.nio.file.Path;
import java.util.Objects;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Resolves directories and file paths used by PocketFiles local storage.
 *
 * <p>
 * The directory structure consists of:
 * <ul>
 * <li>the configured base directory;</li>
 * <li>a {@code files} directory containing stored physical files;</li>
 * <li>a {@code .tmp} directory containing staged temporary files;</li>
 * <li>a {@code metadata.db} SQLite metadata database.</li>
 * </ul>
 *
 * <p>
 * Relative paths stored in metadata are resolved against the files directory.
 */
public final class StorageDirectories {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Name of the directory containing stored physical files.
	 */
	private static final String FILES_DIRECTORY = "files";

	/**
	 * Name of the directory containing staged temporary files.
	 */
	private static final String TEMP_DIRECTORY = ".tmp";

	/**
	 * Name of the SQLite metadata database file.
	 */
	private static final String METADATA_FILE = "metadata.db";

	/**
	 * ? === === === Fields === === ===
	 */

	private final PocketFilesConfig config;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a storage directory resolver.
	 *
	 * @param config the PocketFiles storage configuration
	 * @throws NullPointerException if {@code config} is {@code null}
	 */
	public StorageDirectories(PocketFilesConfig config) {
		this.config = Objects.requireNonNull(
				config,
				"config must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the configured PocketFiles base directory.
	 *
	 * @return the base storage directory
	 */
	public Path getBaseDirectory() {
		return this.config.getBaseDirectory();
	}

	/**
	 * Returns the directory containing stored physical files.
	 *
	 * @return the physical files directory
	 */
	public Path getFilesDirectory() {
		return this.getBaseDirectory().resolve(FILES_DIRECTORY);
	}

	/**
	 * Returns the directory containing staged temporary files.
	 *
	 * @return the temporary files directory
	 */
	public Path getTempDirectory() {
		return this.getBaseDirectory().resolve(TEMP_DIRECTORY);
	}

	/**
	 * Returns the path of the SQLite metadata database.
	 *
	 * @return the metadata database path
	 */
	public Path getDatabasePath() {
		return this.getBaseDirectory().resolve(METADATA_FILE);
	}

	/**
	 * Resolves a storage-relative file path against the physical files
	 * directory.
	 *
	 * <p>
	 * The resolved path is normalized and verified to remain inside the files
	 * directory. Paths containing traversal segments that escape the files
	 * directory are rejected.
	 *
	 * @param relativePath the path stored in metadata, for example
	 *                     {@code 2026/01/02/file.png}
	 * @return the normalized path inside the physical files directory
	 * @throws NullPointerException     if {@code relativePath} is {@code null}
	 * @throws IllegalArgumentException if the resolved path escapes the physical
	 *                                  files directory
	 */
	public Path resolveFilePath(String relativePath) {
		Objects.requireNonNull(relativePath, "relativePath must not be null");

		if (relativePath.isBlank()) {
			throw new IllegalArgumentException("relativePath must not be blank");
		}

		Path filesDirectory = this.getFilesDirectory().normalize();

		Path resolvedPath = filesDirectory
				.resolve(relativePath)
				.normalize();

		if (!resolvedPath.startsWith(filesDirectory)) {
			throw new IllegalArgumentException("relativePath escapes files directory");
		}

		return resolvedPath;
	}
}
