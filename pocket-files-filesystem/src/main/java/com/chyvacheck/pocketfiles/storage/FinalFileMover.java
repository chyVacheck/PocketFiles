/**
 * @file FinalFileMover.java
 * @module pocket-files-filesystem
 * @description Publishes staged files at their final storage paths.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Moves staged files from temporary storage to their final storage location.
 *
 * <p>
 * The final absolute path is resolved through {@link StorageDirectories}
 * using the supplied storage-relative path. Missing parent directories are
 * created before the file is moved.
 */
public final class FinalFileMover {

	/**
	 * ? === === === Fields === === ===
	 */

	private final StorageDirectories storageDirectories;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a final file mover.
	 *
	 * @param storageDirectories the storage directory resolver used to build
	 *                           final file paths
	 * @throws NullPointerException if {@code storageDirectories} is
	 *                              {@code null}
	 */
	public FinalFileMover(StorageDirectories storageDirectories) {
		this.storageDirectories = Objects.requireNonNull(
				storageDirectories,
				"storageDirectories must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Resolves the final path without changing the filesystem.
	 */
	public Path resolve(String relativePath) {
		return this.storageDirectories.resolveFilePath(relativePath);
	}

	/**
	 * Moves a staged file to its final storage location.
	 *
	 * <p>
	 * Parent directories of the final path are created when they do not
	 * already exist.
	 *
	 * @param tempFilePath the current path of the staged temporary file
	 * @param relativePath the destination path relative to the files directory
	 * @return the absolute path of the moved file
	 * @throws NullPointerException     if {@code tempFilePath} or
	 *                                  {@code relativePath} is {@code null}
	 * @throws IllegalArgumentException if {@code relativePath} resolves outside
	 *                                  the physical files directory
	 * @throws IOException              if the destination directories cannot be
	 *                                  created or the file cannot be moved
	 */
	public Path move(Path tempFilePath, String relativePath) throws IOException {
		Objects.requireNonNull(tempFilePath, "tempFilePath must not be null");
		Objects.requireNonNull(relativePath, "relativePath must not be null");

		// Resolve the final path inside the files directory.
		Path finalPath = this.storageDirectories.resolveFilePath(relativePath);

		// Create parent directories if they do not exist yet.
		Files.createDirectories(finalPath.getParent());

		// Move the temporary file to its final location.
		Files.move(tempFilePath, finalPath);

		return finalPath;
	}
}
