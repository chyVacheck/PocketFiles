/**
 * @file StoredFile.java
 * @module pocket-files-core
 * @description Describes published content, including its identity and recorded path.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a physical file that has been written to its final storage
 * location.
 *
 * <p>
 * This record contains the generated physical file identifier, storage paths,
 * content information and integrity metadata.
 *
 * @param uuid         the public UUID of the stored physical file
 * @param originalName the original name of the uploaded file
 * @param relativePath the path of the file relative to the storage root
 * @param extension    the file extension, or {@code null} when absent
 * @param sizeBytes    the size of the stored file in bytes
 * @param sha256       the SHA-256 hash of the stored file contents
 * @param absolutePath the resolved path to the stored file
 */
public record StoredFile(
		UUID uuid,
		String originalName,
		String relativePath,
		String extension,
		long sizeBytes,
		String sha256,
		Path absolutePath) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates, validates and normalizes stored file information.
	 *
	 * @param uuid         the public UUID of the stored physical file
	 * @param originalName the original name of the uploaded file
	 * @param relativePath the path of the file relative to the storage root
	 * @param extension    the file extension, or {@code null} when absent
	 * @param sizeBytes    the size of the stored file in bytes
	 * @param sha256       the SHA-256 hash of the stored file contents
	 * @param absolutePath the resolved path to the stored file
	 * @throws NullPointerException     if {@code uuid}, {@code originalName},
	 *                                  {@code relativePath}, {@code sha256} or
	 *                                  {@code absolutePath} is {@code null}
	 * @throws IllegalArgumentException if a required string is blank,
	 *                                  {@code extension} is blank when present or
	 *                                  {@code sizeBytes} is negative
	 */
	public StoredFile {
		Objects.requireNonNull(uuid, "uuid must not be null");
		Objects.requireNonNull(originalName, "originalName must not be null");
		Objects.requireNonNull(relativePath, "relativePath must not be null");
		Objects.requireNonNull(sha256, "sha256 must not be null");
		Objects.requireNonNull(absolutePath, "absolutePath must not be null");

		originalName = originalName.trim();
		relativePath = relativePath.trim();
		sha256 = sha256.trim();

		if (extension != null) {
			extension = extension.trim();
		}

		if (originalName.isBlank()) {
			throw new IllegalArgumentException("originalName must not be blank");
		}

		if (relativePath.isBlank()) {
			throw new IllegalArgumentException("relativePath must not be blank");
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
	 * Creates stored file information from all available values.
	 *
	 * @param uuid         the public UUID of the stored physical file
	 * @param originalName the original name of the uploaded file
	 * @param relativePath the path of the file relative to the storage root
	 * @param extension    the file extension, or {@code null} when absent
	 * @param sizeBytes    the size of the stored file in bytes
	 * @param sha256       the SHA-256 hash of the stored file contents
	 * @param absolutePath the resolved path to the stored file
	 * @return a stored file instance containing the supplied values
	 * @throws NullPointerException     if {@code uuid}, {@code originalName},
	 *                                  {@code relativePath}, {@code sha256} or
	 *                                  {@code absolutePath} is {@code null}
	 * @throws IllegalArgumentException if a required string is blank,
	 *                                  {@code extension} is blank when present or
	 *                                  {@code sizeBytes} is negative
	 */
	public static StoredFile at(
			UUID uuid,
			String originalName,
			String relativePath,
			String extension,
			long sizeBytes,
			String sha256,
			Path absolutePath) {

		return new StoredFile(
				uuid,
				originalName,
				relativePath,
				extension,
				sizeBytes,
				sha256,
				absolutePath);

	}

}
