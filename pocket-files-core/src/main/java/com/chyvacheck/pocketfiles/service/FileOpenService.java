package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataSession;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

/**
 * Service responsible for resolving existing stored files by file usage UUID.
 */
public final class FileOpenService {
	private final MetadataStore metadataStore;

	private final StorageDirectories storageDirectories;

	/**
	 * Creates a new file open service.
	 *
	 * @param metadataStore metadata backend

	 * @param storageDirectories        storage directory resolver
	 * @throws NullPointerException if one of the dependencies is null
	 */
	public FileOpenService(
			MetadataStore metadataStore,
			StorageDirectories storageDirectories) {
		this.metadataStore = Objects.requireNonNull(
				metadataStore,
				"metadataStore must not be null");

		this.storageDirectories = Objects.requireNonNull(storageDirectories, "storageDirectories must not be null");
	}

	/**
	 * Resolves a stored file by file usage UUID.
	 *
	 * @param fileUsageUuid file usage UUID
	 * @return open file result with metadata and absolute file path
	 * @throws MetadataException if metadata lookup fails
	 * @throws IOException  if the physical file is missing on disk
	 */
	public OpenFileResult open(UUID fileUsageUuid) throws MetadataException, IOException {
		Objects.requireNonNull(fileUsageUuid, "fileUsageUuid must not be null");

		return this.metadataStore.read(session -> {
			FileUsageMetadata fileUsageMetadata = this.findFileUsage(session, fileUsageUuid);
			this.requireActiveFileUsage(fileUsageMetadata);

			PhysicalFileMetadata physicalFileMetadata = this.findPhysicalFile(
					session,
					fileUsageMetadata.physicalFileId());
			this.requireActivePhysicalFile(physicalFileMetadata);

			Path absolutePath = this.storageDirectories.resolveFilePath(physicalFileMetadata.relativePath());
			this.requireExistingFile(absolutePath);

			return OpenFileResult.at(
					fileUsageMetadata,
					physicalFileMetadata,
					absolutePath);
		});
	}

	private FileUsageMetadata findFileUsage(MetadataSession session, UUID fileUsageUuid) throws MetadataException {
		return session.findUsageByUuid(fileUsageUuid)
				.orElseThrow(() -> new IllegalArgumentException("File usage not found: " + fileUsageUuid));
	}

	private PhysicalFileMetadata findPhysicalFile(MetadataSession session, long physicalFileId) throws MetadataException {
		return session.findPhysicalById(physicalFileId)
				.orElseThrow(() -> new IllegalArgumentException("Physical file not found: " + physicalFileId));
	}

	private void requireActiveFileUsage(FileUsageMetadata fileUsageMetadata) {
		if (fileUsageMetadata.status() != FileUsageStatus.ACTIVE) {
			throw new IllegalArgumentException("File usage is not active: " + fileUsageMetadata.uuid());
		}
	}

	private void requireActivePhysicalFile(PhysicalFileMetadata physicalFileMetadata) {
		if (physicalFileMetadata.status() != PhysicalFileStatus.ACTIVE) {
			throw new IllegalArgumentException("Physical file is not active: " + physicalFileMetadata.uuid());
		}
	}

	private void requireExistingFile(Path absolutePath) throws IOException {
		if (!Files.isRegularFile(absolutePath)) {
			throw new NoSuchFileException(absolutePath.toString());
		}
	}
}
