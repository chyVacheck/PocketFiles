/**
 * @file FilePurgeService.java
 * @module pocket-files-core
 * @description Permanently removes bytes after claiming the orphaned physical record.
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
import com.chyvacheck.pocketfiles.storage.ContentStorage;
import com.chyvacheck.pocketfiles.storage.StoredFile;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Service responsible for permanently deleting physical files from disk.
 *
 * <p>
 * This service only purges files that are no longer used by any active file
 * usage.
 */
public final class FilePurgeService {

	/**
	 * ? === === === Fields === === ===
	 */

	private final MetadataStore metadataStore;

	private final ContentStorage storage;
	private final Clock clock;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Wires the metadata claim, byte deletion and audit clock for physical purge.
	 */
	public FilePurgeService(MetadataStore metadataStore, ContentStorage storage, Clock clock) {
		this.metadataStore = Objects.requireNonNull(metadataStore, "metadataStore must not be null");
		this.storage = Objects.requireNonNull(storage, "storage must not be null");
		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Permanently deletes a physical file from disk.
	 *
	 * <p>
	 * The related file usage must already be deleted before purge can be called.
	 *
	 * @param fileUsageUuid file usage UUID
	 * @return deleted or already deleted physical file metadata
	 * @throws IOException  if file deletion from disk fails
	 * @throws MetadataException if metadata lookup or update fails
	 */
	public PhysicalFileMetadata purge(UUID fileUsageUuid) throws IOException, MetadataException {
		Objects.requireNonNull(fileUsageUuid, "fileUsageUuid must not be null");

		long claimedAt = Instant.now(this.clock).toEpochMilli();

		PhysicalFileMetadata physicalFileMetadata = this.metadataStore.inTransaction(session -> {
			FileUsageMetadata fileUsageMetadata = this.findFileUsage(session, fileUsageUuid);

			if (fileUsageMetadata.status() == FileUsageStatus.ACTIVE) {
				throw new IllegalStateException("File usage must be deleted before purge: " + fileUsageUuid);
			}

			PhysicalFileMetadata foundPhysicalFileMetadata = this.findPhysicalFile(
					session,
					fileUsageMetadata.physicalFileId());

			if (foundPhysicalFileMetadata.status() == PhysicalFileStatus.DELETED
					|| foundPhysicalFileMetadata.status() == PhysicalFileStatus.PURGING) {
				return foundPhysicalFileMetadata;
			}

			if (foundPhysicalFileMetadata.status() != PhysicalFileStatus.ORPHANED) {
				throw new IllegalStateException(
						"Physical file must be orphaned before purge: " + foundPhysicalFileMetadata.uuid());
			}

			long activeUsagesCount = session.countActiveUsages(
					foundPhysicalFileMetadata.id());

			if (activeUsagesCount > 0L) {
				throw new IllegalStateException(
						"Cannot purge physical file with active usages: " + foundPhysicalFileMetadata.uuid());
			}

			return session.claimPhysicalPurge(foundPhysicalFileMetadata.id(), claimedAt);
		});

		if (physicalFileMetadata.status() == PhysicalFileStatus.DELETED) {
			return physicalFileMetadata;
		}

		StoredFile storedFile = this.createStoredFileFromPhysicalFileMetadata(physicalFileMetadata);

		this.storage.deleteIfExists(storedFile);

		// If deletion or finalization fails, the committed claim remains and a retry is safe.
		long deletedAt = Instant.now(this.clock).toEpochMilli();
		return this.metadataStore.inTransaction(
				session -> session.finishPhysicalPurge(
						physicalFileMetadata.id(),
						deletedAt));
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
	 * Reconstructs the storage descriptor from the persisted metadata for physical deletion.
	 */
	private StoredFile createStoredFileFromPhysicalFileMetadata(PhysicalFileMetadata physicalFileMetadata) {
		return StoredFile.at(
				physicalFileMetadata.uuid(),
				physicalFileMetadata.originalName(),
				physicalFileMetadata.relativePath(),
				physicalFileMetadata.extension(),
				physicalFileMetadata.sizeBytes(),
				physicalFileMetadata.sha256(),
				this.storage.resolve(physicalFileMetadata.relativePath()));
	}
}
