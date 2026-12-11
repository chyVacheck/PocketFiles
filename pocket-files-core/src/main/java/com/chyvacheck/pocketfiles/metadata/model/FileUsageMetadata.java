/**
 * @file FileUsageMetadata.java
 * @module pocket-files-core
 * @description Represents a logical reference to a physical file and its lifecycle.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.model;

import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;

import java.util.Objects;
import java.util.UUID;

/**
 * Metadata record that represents a logical usage of a physical file.
 *
 * <p>
 * This object mirrors a row from the {@code file_usages} SQLite table.
 * It connects a physical file with an external owner, usage type and
 * optional display metadata.
 *
 * @param id             the database identifier, or {@code null} before
 *                       insertion
 * @param uuid           the public UUID of the file usage
 * @param physicalFileId the database identifier of the related physical file
 * @param usageType      the application-specific type of file usage
 * @param ownerType      the type of entity that owns this usage, or
 *                       {@code null}
 * @param ownerId        the identifier of the owning entity, or {@code null}
 * @param displayName    the display name of the file usage, or {@code null}
 * @param metadataJson   additional metadata represented as JSON, or
 *                       {@code null}
 * @param status         the current lifecycle status of the file usage
 * @param createdAt      the creation timestamp in milliseconds since the Unix
 *                       epoch
 * @param deletedAt      the deletion timestamp in milliseconds since the Unix
 *                       epoch, or {@code null} when active
 */
public record FileUsageMetadata(
		Long id,
		UUID uuid,

		long physicalFileId,

		String usageType,
		String ownerType,
		String ownerId,

		String displayName,
		String metadataJson,

		FileUsageStatus status,
		long createdAt,
		Long deletedAt) {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * The default usage type.
	 */
	private static final String DEFAULT_USAGE_TYPE = "default";

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates, validates and normalizes a file usage metadata instance.
	 *
	 * @param id             the database identifier, or {@code null} before
	 *                       insertion
	 * @param uuid           the public UUID of the file usage
	 * @param physicalFileId the database identifier of the related physical file
	 * @param usageType      the application-specific type of file usage
	 * @param ownerType      the type of entity that owns this usage, or
	 *                       {@code null}
	 * @param ownerId        the identifier of the owning entity, or {@code null}
	 * @param displayName    the display name of the file usage, or {@code null}
	 * @param metadataJson   additional metadata represented as JSON, or
	 *                       {@code null}
	 * @param status         the current lifecycle status of the file usage
	 * @param createdAt      the creation timestamp
	 * @param deletedAt      the deletion timestamp, or {@code null}
	 * @throws NullPointerException     if {@code uuid}, {@code usageType} or
	 *                                  {@code status} is {@code null}
	 * @throws IllegalArgumentException if {@code physicalFileId} is not positive,
	 *                                  a supplied string is blank or a timestamp
	 *                                  is negative
	 */
	public FileUsageMetadata {
		Objects.requireNonNull(uuid, "uuid must not be null");
		Objects.requireNonNull(usageType, "usageType must not be null");
		Objects.requireNonNull(status, "status must not be null");

		usageType = usageType.trim();

		if (ownerType != null) {
			ownerType = ownerType.trim();
		}

		if (ownerId != null) {
			ownerId = ownerId.trim();
		}

		if (displayName != null) {
			displayName = displayName.trim();
		}

		if (metadataJson != null) {
			metadataJson = metadataJson.trim();
		}

		if (physicalFileId <= 0) {
			throw new IllegalArgumentException("physicalFileId must be positive");
		}

		if (usageType.isBlank()) {
			throw new IllegalArgumentException("usageType must not be blank");
		}

		if (ownerType != null
				&& ownerType.isBlank()) {
			throw new IllegalArgumentException("ownerType must not be blank");
		}

		if (ownerId != null
				&& ownerId.isBlank()) {
			throw new IllegalArgumentException("ownerId must not be blank");
		}

		if (displayName != null
				&& displayName.isBlank()) {
			throw new IllegalArgumentException("displayName must not be blank");
		}

		if (metadataJson != null
				&& metadataJson.isBlank()) {
			throw new IllegalArgumentException("metadataJson must not be blank");
		}

		if (createdAt < 0) {
			throw new IllegalArgumentException("createdAt must not be negative");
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
	 * Creates a file usage metadata instance before it is inserted into SQLite.
	 *
	 * <p>
	 * The database {@code id} is unknown before insertion, so it is set to
	 * {@code null}. The usage status is initialized with
	 * {@link FileUsageStatus#ACTIVE}, while a missing or blank usage type is
	 * replaced with the default usage type.
	 *
	 * @param uuid           the public UUID of the file usage
	 * @param physicalFileId the database identifier of the related physical file
	 * @param usageType      the application-specific usage type, or {@code null}
	 *                       to use the default type
	 * @param ownerType      the type of entity that owns this usage, or
	 *                       {@code null}
	 * @param ownerId        the identifier of the owning entity, or {@code null}
	 * @param displayName    the display name of the file usage, or {@code null}
	 * @param metadataJson   additional metadata represented as JSON, or
	 *                       {@code null}
	 * @param createdAt      the creation timestamp
	 * @return a new active file usage metadata instance without a database
	 *         identifier or deletion timestamp
	 * @throws NullPointerException     if {@code uuid} is {@code null}
	 * @throws IllegalArgumentException if {@code physicalFileId} is not positive,
	 *                                  a supplied optional string is blank or
	 *                                  {@code createdAt} is negative
	 */
	public static FileUsageMetadata newUsage(
			UUID uuid,
			long physicalFileId,
			String usageType,
			String ownerType,
			String ownerId,
			String displayName,
			String metadataJson,
			long createdAt) {
		return new FileUsageMetadata(
				null,
				uuid,
				physicalFileId,
				normalizeUsageType(usageType),
				ownerType,
				ownerId,
				displayName,
				metadataJson,
				FileUsageStatus.ACTIVE,
				createdAt,
				null);
	}

	/**
	 * Creates a file usage metadata instance from all available fields.
	 *
	 * @param id             the database identifier, or {@code null} before
	 *                       insertion
	 * @param uuid           the public UUID of the file usage
	 * @param physicalFileId the database identifier of the related physical file
	 * @param usageType      the application-specific type of file usage
	 * @param ownerType      the type of entity that owns this usage, or
	 *                       {@code null}
	 * @param ownerId        the identifier of the owning entity, or {@code null}
	 * @param displayName    the display name of the file usage, or {@code null}
	 * @param metadataJson   additional metadata represented as JSON, or
	 *                       {@code null}
	 * @param status         the current lifecycle status of the file usage
	 * @param createdAt      the creation timestamp
	 * @param deletedAt      the deletion timestamp, or {@code null}
	 * @return a file usage metadata instance containing all supplied values
	 * @throws NullPointerException     if {@code uuid}, {@code usageType} or
	 *                                  {@code status} is {@code null}
	 * @throws IllegalArgumentException if {@code physicalFileId} is not positive,
	 *                                  a supplied string is blank or a timestamp
	 *                                  is negative
	 */
	public static FileUsageMetadata at(
			Long id,
			UUID uuid,
			long physicalFileId,
			String usageType,
			String ownerType,
			String ownerId,
			String displayName,
			String metadataJson,
			FileUsageStatus status,
			long createdAt,
			Long deletedAt) {
		return new FileUsageMetadata(
				id,
				uuid,
				physicalFileId,
				usageType,
				ownerType,
				ownerId,
				displayName,
				metadataJson,
				status,
				createdAt,
				deletedAt);
	}

	/**
	 * Returns the default usage type when the provided usage type is null or blank.
	 *
	 * @param usageType the type of the usage
	 * @return the normalized usage type
	 */
	private static String normalizeUsageType(String usageType) {
		if (usageType == null
				|| usageType.isBlank()) {
			return DEFAULT_USAGE_TYPE;
		}

		return usageType;
	}
}
