/**
 * @file StorageInitializer.java
 * @module pocket-files-filesystem
 * @description Prepares local directories required by the filesystem adapter.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;

/**
 * Initializes the local directory structure required by PocketFiles.
 *
 * <p>
 * Initialization creates the base storage directory, the directory containing
 * final physical files and the directory used for temporary files.
 *
 * <p>
 * The operation is idempotent. Existing directories are preserved and do not
 * cause initialization to fail.
 */
public final class StorageInitializer {

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * Storage directories that must be initialized.
	 */
	private final StorageDirectories directories;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a storage initializer.
	 *
	 * @param directories the storage directories to initialize
	 * @throws NullPointerException if {@code directories} is {@code null}
	 */
	public StorageInitializer(StorageDirectories directories) {
		this.directories = Objects.requireNonNull(
				directories,
				"directories must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates all directories required by PocketFiles local storage.
	 *
	 * @throws IOException if one or more directories cannot be created
	 */
	public void initialize() throws IOException {
		this.createBaseDirectory();
		this.createFilesDirectory();
		this.createTempDirectory();
	}

	/**
	 * Creates the root PocketFiles storage directory when it does not exist.
	 *
	 * @throws IOException if the directory cannot be created
	 */
	private void createBaseDirectory() throws IOException {
		Files.createDirectories(this.directories.getBaseDirectory());
	}

	/**
	 * Creates the directory for final physical files when it does not exist.
	 *
	 * @throws IOException if the directory cannot be created
	 */
	private void createFilesDirectory() throws IOException {
		Files.createDirectories(this.directories.getFilesDirectory());
	}

	/**
	 * Creates the temporary file directory when it does not exist.
	 *
	 * @throws IOException if the directory cannot be created
	 */
	private void createTempDirectory() throws IOException {
		Files.createDirectories(this.directories.getTempDirectory());
	}
}
