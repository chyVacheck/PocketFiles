/**
 * @file FileDeleteService.java
 * @module pocket-files-core
 * @description Soft-deletes a usage and marks unreferenced physical content as orphaned.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Service responsible for soft deleting file usages.
 *
 * <p>
 * This service marks logical file usages as deleted. If the deleted usage was
 * the last active usage of a physical file, the physical file is marked as
 * orphaned.
 */
public final class FileDeleteService {

	/**
	 * ? === === === Fields === === ===
	 */

	private final MetadataStore metadataStore;

	private final Clock clock;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a new file delete service.
	 *
	 * @param metadataStore metadata backend

	 * @param clock                  clock used to generate deletion timestamps
	 * @throws NullPointerException if one of the dependencies is null
	 */
	public FileDeleteService(
			MetadataStore metadataStore,
			Clock clock) {
		this.metadataStore = Objects.requireNonNull(metadataStore, "metadataStore must not be null");

		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

	// ? methods

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Soft deletes a file usage by UUID.
	 *
	 * <p>
	 * If the file usage is already deleted, the current metadata is returned
	 * without changing {@code deletedAt}.
	 *
	 * @param fileUsageUuid file usage UUID
	 * @return updated or already deleted file usage metadata
	 * @throws MetadataException if metadata lookup or update fails
	 */
	public FileUsageMetadata delete(UUID fileUsageUuid) throws MetadataException {
		Objects.requireNonNull(fileUsageUuid, "fileUsageUuid must not be null");

		// Generate the current timestamp
		long deletedAt = Instant.now(this.clock).toEpochMilli();

		return this.metadataStore.inTransaction(session -> {
			FileUsageMetadata fileUsageMetadata = session.findUsageByUuid(fileUsageUuid)
					.orElseThrow(() -> new IllegalArgumentException("File usage not found: " + fileUsageUuid));

			if (fileUsageMetadata.status() == FileUsageStatus.DELETED) {
				return fileUsageMetadata;
			}

			FileUsageMetadata deletedFileUsageMetadata = session.markUsageDeleted(
					fileUsageMetadata.id(),
					deletedAt);

			long activeUsagesCount = session.countActiveUsages(
					deletedFileUsageMetadata.physicalFileId());

			if (activeUsagesCount == 0L) {
				session.markPhysicalOrphaned(
						deletedFileUsageMetadata.physicalFileId(),
						deletedAt);
			}

			return deletedFileUsageMetadata;
		});

	}

}
