/**
 * @file StagedFile.java
 * @module pocket-files-core
 * @description Describes temporary uploaded content before publication.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Represents a file that was written to the temporary storage area.
 *
 * <p>
 * A staged file is not a final stored file yet. It is used to calculate
 * metadata such as size and SHA-256 before deciding whether the file should be
 * moved to final storage or discarded as a duplicate.
 *
 * @param originalName the original name supplied for the file
 * @param extension    the normalized file extension, or {@code null} when the
 *                     file has no extension
 * @param sizeBytes    the size of the staged file in bytes
 * @param sha256       the SHA-256 hash of the staged file
 * @param tempFilePath the absolute or storage-relative path to the temporary
 *                     file
 */
public record StagedFile(
		String originalName,
		String extension,
		long sizeBytes,
		String sha256,
		Path tempFilePath) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Validates and normalizes the staged file metadata.
	 *
	 * @param originalName the original name supplied for the file
	 * @param extension    the file extension, or {@code null} when absent
	 * @param sizeBytes    the size of the file in bytes
	 * @param sha256       the SHA-256 hash of the file
	 * @param tempFilePath the path to the temporary file
	 * @throws NullPointerException     if {@code originalName}, {@code sha256},
	 *                                  or {@code tempFilePath} is {@code null}
	 * @throws IllegalArgumentException if a textual value is blank or
	 *                                  {@code sizeBytes} is negative
	 */
	public StagedFile {
		Objects.requireNonNull(originalName, "originalName must not be null");
		Objects.requireNonNull(sha256, "sha256 must not be null");
		Objects.requireNonNull(tempFilePath, "tempFilePath must not be null");

		originalName = originalName.trim();
		sha256 = sha256.trim();

		if (extension != null) {
			extension = extension.trim();
		}

		if (originalName.isBlank()) {
			throw new IllegalArgumentException("originalName must not be blank");
		}

		if (extension != null
				&& extension.isBlank()) {
			throw new IllegalArgumentException("extension must not be blank");
		}

		if (sizeBytes < 0) {
			throw new IllegalArgumentException("sizeBytes must not be negative");
		}

		if (sha256.isBlank()) {
			throw new IllegalArgumentException("sha256 must not be blank");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a new {@link StagedFile} instance with the specified values.
	 *
	 * @param originalName The original name of the file.
	 * @param extension    The file extension.
	 * @param sizeBytes    The size in bytes of the file.
	 * @param sha256       The SHA-256 hash of the file.
	 * @param tempFilePath The path to the temporary file on disk.
	 * @return The created {@link StagedFile} instance.
	 * @throws NullPointerException     if any of the required fields is
	 *                                  {@code null}
	 * @throws IllegalArgumentException if any of the required fields are blank or
	 *                                  negative
	 */
	public static StagedFile at(
			String originalName,
			String extension,
			long sizeBytes,
			String sha256,
			Path tempFilePath) {
		return new StagedFile(
				originalName,
				extension,
				sizeBytes,
				sha256,
				tempFilePath);
	}
}
