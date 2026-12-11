/**
 * @file FileSaveService.java
 * @module pocket-files-core
 * @description Coordinates staged upload, deduplication and metadata persistence.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.storage.ContentStorage;
import com.chyvacheck.pocketfiles.storage.StagedFile;
import com.chyvacheck.pocketfiles.storage.StoredFile;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Service responsible for saving files through PocketFiles.
 *
 * <p>
 * This service coordinates local file staging, deduplication, final file
 * storage
 * and metadata persistence.
 */
public final class FileSaveService {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final System.Logger LOGGER = System.getLogger(FileSaveService.class.getName());

	/**
	 * ? === === === Fields === === ===
	 */

	private final ContentStorage storage;
	private final MetadataStore metadataStore;
	private final Clock clock;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Wires the two storage backends and the clock for staged, recoverable saves.
	 */
	public FileSaveService(ContentStorage storage, MetadataStore metadataStore, Clock clock) {
		this.storage = Objects.requireNonNull(storage, "storage must not be null");
		this.metadataStore = Objects.requireNonNull(metadataStore, "metadataStore must not be null");
		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Saves a file and creates metadata records for it.
	 *
	 * <p>
	 * If publication may have succeeded, reconcile the reserved usage before
	 * removing any bytes; a durable receipt survives process interruption.
	 *
	 * @param command save file command
	 * @return result containing stored file and created metadata records
	 * @throws IOException  if local file storage fails
	 * @throws MetadataException if metadata persistence fails
	 */
	public SaveFileResult save(SaveFileCommand command) throws IOException, MetadataException {
		Objects.requireNonNull(command, "command must not be null");

		Instant now = Instant.now(this.clock);
		long createdAt = now.toEpochMilli();
		LocalDateTime dateTime = LocalDateTime.ofInstant(now, ZoneOffset.UTC);

		StagedFile stagedFile = this.storage.stage(
				command.inputStream(),
				command.originalName());

		var attempt = new SaveAttempt();
		try {
			SaveFileResult result;
			try {
				result = this.metadataStore.inTransactionWithIo(session -> {
					Optional<PhysicalFileMetadata> existing = session.findPhysicalByHashAndSize(
							stagedFile.sha256(),
							stagedFile.sizeBytes());
					if (existing.isPresent()) {
						var candidate = existing.orElseThrow();
						if (candidate.status() == PhysicalFileStatus.PURGING) {
							throw new MetadataException("Physical file is pending purge: " + candidate.uuid());
						}
						attempt.result = this.saveUsageForExistingPhysicalFile(
								session,
								command,
								candidate,
								createdAt,
								attempt.usageId);
					} else {
						attempt.candidate = this.storage.plan(stagedFile, dateTime);
						attempt.receipt = this.storage.record(attempt.usageId, stagedFile, attempt.candidate);
						try {
							this.storage.publish(stagedFile, attempt.candidate);
							attempt.published = true;
						} catch (FileAlreadyExistsException collision) {
							// The conflicting file does not belong to this upload.
							attempt.finishReceipt(collision);
							throw collision;
						}
						attempt.result = this.saveNewPhysicalFileAndUsage(
								session,
								command,
								attempt.candidate,
								createdAt,
								attempt.usageId);
					}
					return attempt.result;
				});
			} catch (IOException | MetadataException | RuntimeException failure) {
				result = this.reconcileFailedSave(attempt, stagedFile, failure);
				if (result == null)
					throw failure;
			}

			attempt.finishReceipt(null);
			try {
				this.storage.deleteIfExists(stagedFile);
			} catch (IOException | SecurityException cleanupFailure) {
				// A committed save must not look like a failed save that should be retried.
				LOGGER.log(System.Logger.Level.WARNING, "Could not remove a staged copy after save", cleanupFailure);
			}
			return result;
		} finally {
			attempt.closeReceipt();
		}
	}

	/**
	 * Recovers a lost acknowledgement or cleans up only a known rollback.
	 */
	private SaveFileResult reconcileFailedSave(SaveAttempt attempt, StagedFile staged, Exception failure) {
		boolean rolledBack = attempt.result == null;
		if (!rolledBack) {
			try {
				if (this.metadataStore.wasSaveCommitted(attempt.usageId))
					return attempt.result;
				rolledBack = true;
			} catch (IOException | MetadataException | RuntimeException unavailable) {
				// A failed readback is not proof of rollback. Recovery must keep the bytes.
				if (unavailable != failure)
					failure.addSuppressed(unavailable);
			}
		}

		if (rolledBack
				&& attempt.published) {
			try {
				this.storage.deleteIfExists(attempt.candidate);
				attempt.finishReceipt(failure);
			} catch (IOException | SecurityException cleanup) {
				failure.addSuppressed(cleanup);
			}
		}
		try {
			this.storage.deleteIfExists(staged);
		} catch (IOException | SecurityException cleanup) {
			failure.addSuppressed(cleanup);
		}
		return null;
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Tracks publication and commit evidence for cleanup after a failed save.
	 */
	private static final class SaveAttempt {

		/**
		 * ? === === === Fields === === ===
		 */

		private final UUID usageId = UUID.randomUUID();
		private ContentStorage.SaveIntent receipt;
		private StoredFile candidate;
		private boolean published;
		private SaveFileResult result;

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Finishes a reconciled save receipt and reports a cleanup failure without masking the original failure.
		 */
		private void finishReceipt(Exception failure) {
			if (this.receipt == null)
				return;
			try {
				this.receipt.finish();
				this.receipt = null;
			} catch (IOException | SecurityException cleanup) {
				if (failure != null)
					failure.addSuppressed(cleanup);
				else
					LOGGER.log(System.Logger.Level.WARNING, "Could not remove save recovery receipt", cleanup);
			}
		}

		/**
		 * Releases the receipt lock without discarding evidence needed by crash recovery.
		 */
		private void closeReceipt() {
			if (this.receipt == null)
				return;
			try {
				this.receipt.close();
			} catch (IOException cleanup) {
				LOGGER.log(System.Logger.Level.WARNING, "Could not close save recovery receipt", cleanup);
			}
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Saves a new file usage metadata record for an existing physical file.
	 *
	 * @param session              metadata session
	 * @param command              save file command
	 * @param physicalFileMetadata existing physical file metadata
	 * @param createdAt            timestamp of the record
	 * @param usageId reserved file usage UUID
	 * @return result containing stored file and created metadata records
	 * @throws MetadataException if metadata persistence fails
	 */
	private SaveFileResult saveUsageForExistingPhysicalFile(
			MetadataSession session,
			SaveFileCommand command,
			PhysicalFileMetadata physicalFileMetadata,
			long createdAt,
			UUID usageId) throws IOException, MetadataException {

		StoredFile storedFile = this.createStoredFileFromPhysicalFileMetadata(physicalFileMetadata);
		try {
			this.storage.requireReusable(storedFile);
		} catch (IOException exception) {
			throw new IOException("Cannot reuse stored content for physical file " + storedFile.uuid(), exception);
		}

		// If the file is orphaned, mark it as active
		if (physicalFileMetadata.status() == PhysicalFileStatus.ORPHANED) {
			physicalFileMetadata = session.markPhysicalActive(
					physicalFileMetadata.id(),
					createdAt);
		}

		FileUsageMetadata fileUsageMetadata = this.createFileUsageMetadata(
				command,
				physicalFileMetadata.id(),
				createdAt,
				usageId);

		FileUsageMetadata insertedFileUsageMetadata = session.insertUsage(fileUsageMetadata);

		return SaveFileResult.at(
				storedFile,
				physicalFileMetadata,
				insertedFileUsageMetadata);
	}

	/**
	 * Saves a new physical file and creates metadata records for it.
	 *
	 * @param session metadata session
	 * @param command    save file command
	 * @param storedFile stored file record
	 * @param createdAt  timestamp of the record
	 * @param usageId reserved file usage UUID
	 * @return result containing stored file and created metadata records
	 * @throws MetadataException if metadata persistence fails
	 */
	private SaveFileResult saveNewPhysicalFileAndUsage(
			MetadataSession session,
			SaveFileCommand command,
			StoredFile storedFile,
			long createdAt,
			UUID usageId) throws MetadataException {
		PhysicalFileMetadata physicalFileMetadata = PhysicalFileMetadata.newFile(
				storedFile.uuid(),
				storedFile.originalName(),
				storedFile.relativePath(),
				command.mimeType(),
				storedFile.extension(),
				storedFile.sizeBytes(),
				storedFile.sha256(),
				createdAt);

		PhysicalFileMetadata insertedPhysicalFileMetadata = session.insertPhysical(
				physicalFileMetadata);

		FileUsageMetadata fileUsageMetadata = this.createFileUsageMetadata(
				command,
				insertedPhysicalFileMetadata.id(),
				createdAt,
				usageId);

		FileUsageMetadata insertedFileUsageMetadata = session.insertUsage(fileUsageMetadata);

		return SaveFileResult.at(
				storedFile,
				insertedPhysicalFileMetadata,
				insertedFileUsageMetadata);
	}

	/**
	 * Creates a new stored file record from physical file metadata.
	 *
	 * @param physicalFileMetadata physical file metadata
	 * @return new stored file record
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

	/**
	 * Creates a new file usage metadata record.
	 *
	 * @param command        save file command
	 * @param physicalFileId ID of the physical file
	 * @param createdAt      timestamp of the record
	 * @return new file usage metadata record
	 */
	private FileUsageMetadata createFileUsageMetadata(
			SaveFileCommand command,
			long physicalFileId,
			long createdAt,
			UUID usageId) {
		return FileUsageMetadata.newUsage(
				usageId,
				physicalFileId,
				command.usageType(),
				command.ownerType(),
				command.ownerId(),
				command.displayName(),
				command.metadataJson(),
				createdAt);
	}

}
