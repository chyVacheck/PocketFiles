/**
 * @file FileRestoreService.java
 * @module pocket-files-core
 * @description Restores a deleted usage while its physical content is still available.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Service responsible for restoring soft deleted file usages.
 *
 * <p>
 * This service marks logical file usages as active. If the related physical
 * file
 * is orphaned, it is marked as active too.
 */
public final class FileRestoreService {

	/**
	 * ? === === === Fields === === ===
	 */

	private final MetadataStore metadataStore;

	private final Clock clock;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a new file restore service.
	 *
	 * @param metadataStore metadata backend

	 * @param clock                  clock used to generate status change timestamps
	 * @throws NullPointerException if one of the dependencies is null
	 */
	public FileRestoreService(
			MetadataStore metadataStore,
			Clock clock) {
		this.metadataStore = Objects.requireNonNull(metadataStore, "metadataStore must not be null");

		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Restores a soft deleted file usage by UUID.
	 *
	 * <p>
	 * If the file usage is already active, the current metadata is returned
	 * without changes.
	 *
	 * @param fileUsageUuid file usage UUID
	 * @return restored or already active file usage metadata
	 * @throws MetadataException if metadata lookup or update fails
	 */
	public FileUsageMetadata restore(UUID fileUsageUuid) throws MetadataException {
		Objects.requireNonNull(fileUsageUuid, "fileUsageUuid must not be null");

		long statusChangedAt = Instant.now(this.clock).toEpochMilli();

		return this.metadataStore.inTransaction(session -> {
			FileUsageMetadata fileUsageMetadata = this.findFileUsage(session, fileUsageUuid);

			if (fileUsageMetadata.status() == FileUsageStatus.ACTIVE) {
				return fileUsageMetadata;
			}

			PhysicalFileMetadata physicalFileMetadata = this.findPhysicalFile(
					session,
					fileUsageMetadata.physicalFileId());

			if (physicalFileMetadata.status() == PhysicalFileStatus.PURGING) {
				throw new MetadataException("Physical file is pending purge: " + physicalFileMetadata.uuid());
			}
			this.requireRestorablePhysicalFile(physicalFileMetadata);

			if (physicalFileMetadata.status() == PhysicalFileStatus.ORPHANED) {
				session.markPhysicalActive(
						physicalFileMetadata.id(),
						statusChangedAt);
			}

			return session.markUsageActive(
					fileUsageMetadata.id());
		});
	}

	// ? helpers

	/**
	 * Resolves the requested usage or reports that it no longer exists.
	 */
	private FileUsageMetadata findFileUsage(MetadataSession session, UUID fileUsageUuid) throws MetadataException {
		return session.findUsageByUuid(fileUsageUuid)
				.orElseThrow(() -> new IllegalArgumentException("File usage not found: " + fileUsageUuid));
	}

	/**
	 * Resolves the physical record referenced by the usage or reports a missing reference.
	 */
	private PhysicalFileMetadata findPhysicalFile(MetadataSession session, long physicalFileId)
			throws MetadataException {
		return session.findPhysicalById(physicalFileId)
				.orElseThrow(() -> new IllegalArgumentException("Physical file not found: " + physicalFileId));
	}

	/**
	 * Rejects restoration if the physical record cannot be reused.
	 */
	private void requireRestorablePhysicalFile(PhysicalFileMetadata physicalFileMetadata) {
		if (physicalFileMetadata.status() == PhysicalFileStatus.DELETED) {
			throw new IllegalStateException("Physical file is deleted: " + physicalFileMetadata.uuid());
		}

		if (physicalFileMetadata.status() == PhysicalFileStatus.MISSING) {
			throw new IllegalStateException("Physical file is missing: " + physicalFileMetadata.uuid());
		}

		if (physicalFileMetadata.status() == PhysicalFileStatus.FAILED) {
			throw new IllegalStateException("Physical file is failed: " + physicalFileMetadata.uuid());
		}
	}
}
