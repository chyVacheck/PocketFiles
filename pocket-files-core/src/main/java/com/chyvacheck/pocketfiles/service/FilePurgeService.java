package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.storage.LocalFileDeleter;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;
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

	private final MetadataStore metadataStore;

	private final LocalFileDeleter localFileDeleter;

	private final StorageDirectories storageDirectories;

	private final Clock clock;

	/**
	 * Creates a new file purge service.
	 *
	 * @param metadataStore metadata backend

	 * @param localFileDeleter       local file deleter
	 * @param storageDirectories     storage directories
	 * @param clock                  clock used to generate deletion timestamps
	 * @throws NullPointerException if one of the dependencies is null
	 */
	public FilePurgeService(
			MetadataStore metadataStore,
			LocalFileDeleter localFileDeleter,
			StorageDirectories storageDirectories,
			Clock clock) {
		this.metadataStore = Objects.requireNonNull(metadataStore, "metadataStore must not be null");

		this.localFileDeleter = Objects.requireNonNull(localFileDeleter, "localFileDeleter must not be null");
		this.storageDirectories = Objects.requireNonNull(storageDirectories, "storageDirectories must not be null");
		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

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

		this.localFileDeleter.deleteIfExists(storedFile);

		// If deletion or finalization fails, the committed claim remains and a retry is safe.
		long deletedAt = Instant.now(this.clock).toEpochMilli();
		return this.metadataStore.inTransaction(session -> session.finishPhysicalPurge(
				physicalFileMetadata.id(),
				deletedAt));
	}

	// ? helpers

	private FileUsageMetadata findFileUsage(MetadataSession session, UUID fileUsageUuid) throws MetadataException {
		return session.findUsageByUuid(fileUsageUuid)
				.orElseThrow(() -> new IllegalArgumentException("File usage not found: " + fileUsageUuid));
	}

	private PhysicalFileMetadata findPhysicalFile(MetadataSession session, long physicalFileId) throws MetadataException {
		return session.findPhysicalById(physicalFileId)
				.orElseThrow(() -> new IllegalArgumentException("Physical file not found: " + physicalFileId));
	}

	private StoredFile createStoredFileFromPhysicalFileMetadata(PhysicalFileMetadata physicalFileMetadata) {
		return StoredFile.at(
				physicalFileMetadata.uuid(),
				physicalFileMetadata.originalName(),
				physicalFileMetadata.relativePath(),
				physicalFileMetadata.extension(),
				physicalFileMetadata.sizeBytes(),
				physicalFileMetadata.sha256(),
				this.storageDirectories.resolveFilePath(physicalFileMetadata.relativePath()));
	}
}
