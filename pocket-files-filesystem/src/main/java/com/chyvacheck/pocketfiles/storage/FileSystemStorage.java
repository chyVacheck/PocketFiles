/**
 * @file FileSystemStorage.java
 * @module pocket-files-filesystem
 * @description Stores PocketFiles content on a local filesystem.
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.UUID;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.storage.path.FilePathStrategyFactory;

/**
 * Local implementation of {@link ContentStorage}. Preserves the existing
 * on-disk layout and reconciles interrupted writes through {@link SaveRecoveryJournal}.
 */
public final class FileSystemStorage implements ContentStorage {

	/**
	 * ? === === === Fields === === ===
	 */

	private final StorageDirectories directories;
	private final LocalFileStorage files;
	private final LocalFileDeleter deleter = new LocalFileDeleter();
	private final SaveRecoveryJournal recovery;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Uses the configured storage root, path layout and maximum upload size.
	 */
	public FileSystemStorage(PocketFilesConfig config) {
		this.directories = new StorageDirectories(config);
		this.files = new LocalFileStorage(
				new TempFileWriter(this.directories, config.getMaxFileSizeBytes()),
				FilePathStrategyFactory.at(config.getFilePathLayout()),
				new FinalFileMover(this.directories));
		this.recovery = new SaveRecoveryJournal(this.directories);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Prepares the backend before it is used for file operations.
	 */
	@Override
	public void initialize() throws IOException {
		new StorageInitializer(this.directories).initialize();
	}

	/**
	 * Reconciles interrupted file writes with authoritative metadata before serving new operations.
	 */
	@Override
	public void recover(MetadataStore metadataStore) throws IOException {
		this.recovery.recover(metadataStore);
	}

	/**
	 * Writes the upload to temporary storage and returns its size and checksum before publication.
	 */
	@Override
	public StagedFile stage(InputStream input, String originalName) throws IOException {
		return this.files.stage(input, originalName);
	}

	/**
	 * Chooses the final content location without publishing or writing the bytes.
	 */
	@Override
	public StoredFile plan(StagedFile staged, LocalDateTime dateTime) {
		return this.files.plan(staged, dateTime);
	}

	/**
	 * Records the save intent before publishing so an interrupted save can be reconciled.
	 */
	@Override
	public SaveIntent record(UUID usageId, StagedFile staged, StoredFile candidate) throws IOException {
		return this.recovery.record(usageId, staged, candidate);
	}

	/**
	 * Makes the staged bytes available at the candidate location without replacing an existing object.
	 */
	@Override
	public void publish(StagedFile staged, StoredFile candidate) throws IOException {
		this.files.publish(staged, candidate);
	}

	/**
	 * Removes the selected file if present; a missing file is already a successful cleanup.
	 */
	@Override
	public void deleteIfExists(StagedFile staged) throws IOException {
		this.deleter.deleteIfExists(staged);
	}

	/**
	 * Removes the selected file if present; a missing file is already a successful cleanup.
	 */
	@Override
	public void deleteIfExists(StoredFile stored) throws IOException {
		this.deleter.deleteIfExists(stored);
	}

	/**
	 * Resolves a storage-relative location without requiring the file to exist.
	 */
	@Override
	public Path resolve(String relativePath) {
		return this.directories.resolveFilePath(relativePath);
	}

	/**
	 * Resolves the recorded location and fails if usable content is missing.
	 */
	@Override
	public Path requireExisting(String relativePath) throws IOException {
		var path = this.resolve(relativePath);
		if (!Files.isRegularFile(path))
			throw new NoSuchFileException(path.toString());
		return path;
	}

	/**
	 * Rejects symlinks, non-regular files and content whose size differs from metadata.
	 */
	@Override
	public void requireReusable(StoredFile stored) throws IOException {
		var attributes = Files.readAttributes(
				stored.absolutePath(),
				BasicFileAttributes.class,
				LinkOption.NOFOLLOW_LINKS);
		if (!attributes.isRegularFile()
				|| attributes.size() != stored.sizeBytes()) {
			throw new IOException("Stored content is not a regular file of the recorded size");
		}
	}
}
