/**
 * @file PhysicalFileMetadata.java
 * @module pocket-files-core
 * @description Describes stored bytes, their identity and physical lifecycle.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.model;

import java.util.Objects;
import java.util.UUID;

import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;

/**
 * Metadata record that represents a physical file stored on disk.
 *
 * <p>
 * This object mirrors a row from the {@code physical_files} SQLite table.
 * It contains file identity, storage path, content information and lifecycle
 * status.
 *
 * @param id              the database identifier, or {@code null} before
 *                        insertion
 * @param uuid            the public UUID of the physical file
 * @param originalName    the original name of the uploaded file
 * @param relativePath    the path of the file relative to the storage root
 * @param mimeType        the MIME type of the file, or {@code null} when
 *                        unknown
 * @param extension       the file extension, or {@code null} when absent
 * @param sizeBytes       the size of the file in bytes
 * @param sha256          the SHA-256 hash of the file contents
 * @param status          the current lifecycle status of the physical file
 * @param createdAt       the creation timestamp
 * @param statusChangedAt the timestamp of the latest status change
 * @param deletedAt       the deletion timestamp, or {@code null} when not
 *                        deleted
 */
public record PhysicalFileMetadata(
		Long id,
		UUID uuid,

		String originalName,
		String relativePath,

		String mimeType,
		String extension,

		long sizeBytes,
		String sha256,

		PhysicalFileStatus status,
		long createdAt,
		long statusChangedAt,
		Long deletedAt) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates, validates and normalizes a physical file metadata instance.
	 *
	 * @param id              the database identifier, or {@code null} before
	 *                        insertion
	 * @param uuid            the public UUID of the physical file
	 * @param originalName    the original name of the uploaded file
	 * @param relativePath    the path of the file relative to the storage root
	 * @param mimeType        the MIME type of the file, or {@code null}
	 * @param extension       the file extension, or {@code null}
	 * @param sizeBytes       the size of the file in bytes
	 * @param sha256          the SHA-256 hash of the file contents
	 * @param status          the current lifecycle status
	 * @param createdAt       the creation timestamp
	 * @param statusChangedAt the timestamp of the latest status change
	 * @param deletedAt       the deletion timestamp, or {@code null}
	 * @throws NullPointerException     if {@code uuid}, {@code originalName},
	 *                                  {@code relativePath}, {@code sha256} or
	 *                                  {@code status} is {@code null}
	 * @throws IllegalArgumentException if a required string is blank, the file
	 *                                  size is negative or a timestamp is negative
	 */
	public PhysicalFileMetadata {
		Objects.requireNonNull(uuid, "uuid must not be null");
		Objects.requireNonNull(originalName, "originalName must not be null");
		Objects.requireNonNull(relativePath, "relativePath must not be null");
		Objects.requireNonNull(sha256, "sha256 must not be null");
		Objects.requireNonNull(status, "status must not be null");

		originalName = originalName.trim();
		relativePath = relativePath.trim();
		sha256 = sha256.trim();

		if (mimeType != null) {
			mimeType = mimeType.trim();
		}

		if (extension != null) {
			extension = extension.trim();
		}

		if (originalName.isBlank()) {
			throw new IllegalArgumentException("originalName must not be blank");
		}

		if (relativePath.isBlank()) {
			throw new IllegalArgumentException("relativePath must not be blank");
		}

		if (mimeType != null
				&& mimeType.isBlank()) {
			throw new IllegalArgumentException("mimeType must not be blank");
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

		if (createdAt < 0) {
			throw new IllegalArgumentException("createdAt must not be negative");
		}

		if (statusChangedAt < 0) {
			throw new IllegalArgumentException("statusChangedAt must not be negative");
		}

		if (deletedAt != null
				&& deletedAt < 0) {
			throw new IllegalArgumentException("deletedAt must not be negative");
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a physical file metadata instance before it is inserted into SQLite.
	 *
	 * <p>
	 * The database {@code id} is unknown before insertion, so it is set to
	 * {@code null}. The initial status is {@link PhysicalFileStatus#ACTIVE},
	 * while {@code statusChangedAt} is initialized with {@code createdAt}.
	 *
	 * @param uuid         the public UUID of the physical file
	 * @param originalName the original name of the uploaded file
	 * @param relativePath the path of the file relative to the storage root
	 * @param mimeType     the MIME type of the file, or {@code null}
	 * @param extension    the file extension, or {@code null}
	 * @param sizeBytes    the size of the file in bytes
	 * @param sha256       the SHA-256 hash of the file contents
	 * @param createdAt    the creation timestamp in milliseconds since the Unix
	 *                     epoch
	 * @return a new physical file metadata instance with {@code ACTIVE} status,
	 *         no database identifier and no deletion timestamp
	 * @throws NullPointerException     if {@code uuid}, {@code originalName},
	 *                                  {@code relativePath} or {@code sha256}
	 *                                  is {@code null}
	 * @throws IllegalArgumentException if a required string is blank, the file
	 *                                  size is negative or a timestamp is negative
	 */
	public static PhysicalFileMetadata newFile(
			UUID uuid,
			String originalName,
			String relativePath,
			String mimeType,
			String extension,
			long sizeBytes,
			String sha256,
			long createdAt) {
		return new PhysicalFileMetadata(
				null,
				uuid,
				originalName,
				relativePath,
				mimeType,
				extension,
				sizeBytes,
				sha256,
				PhysicalFileStatus.ACTIVE,
				createdAt,
				createdAt,
				null);
	}

	/**
	 * Creates a physical file metadata instance from all available fields.
	 *
	 * @param id              the database identifier, or {@code null} before
	 *                        insertion
	 * @param uuid            the public UUID of the physical file
	 * @param originalName    the original name of the uploaded file
	 * @param relativePath    the path of the file relative to the storage root
	 * @param mimeType        the MIME type of the file, or {@code null}
	 * @param extension       the file extension, or {@code null}
	 * @param sizeBytes       the size of the file in bytes
	 * @param sha256          the SHA-256 hash of the file contents
	 * @param status          the current lifecycle status
	 * @param createdAt       the creation timestamp in milliseconds since the Unix
	 *                        epoch
	 * @param statusChangedAt the timestamp of the latest status change in
	 *                        milliseconds since the Unix epoch
	 * @param deletedAt       the deletedAt timestamp in milliseconds since the Unix
	 *                        epoch, or {@code null}
	 * @return a physical file metadata instance containing
	 *         all supplied values
	 * @throws NullPointerException     if {@code uuid}, {@code originalName},
	 *                                  {@code relativePath}, {@code sha256} or
	 *                                  {@code status} is {@code null}
	 * @throws IllegalArgumentException if a required string is blank, the file
	 *                                  size is negative or a timestamp is negative
	 */
	public static PhysicalFileMetadata at(
			Long id,
			UUID uuid,
			String originalName,
			String relativePath,
			String mimeType,
			String extension,
			long sizeBytes,
			String sha256,
			PhysicalFileStatus status,
			long createdAt,
			long statusChangedAt,
			Long deletedAt) {
		return new PhysicalFileMetadata(
				id,
				uuid,
				originalName,
				relativePath,
				mimeType,
				extension,
				sizeBytes,
				sha256,
				status,
				createdAt,
				statusChangedAt,
				deletedAt);
	}
}
