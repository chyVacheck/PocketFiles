/**
 * @file FileSystemStorage.java
 * @module pocket-files-filesystem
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

/** Local content adapter; preserves the existing on-disk layout and recovery journal. */
public final class FileSystemStorage implements ContentStorage {
	private final StorageDirectories directories;
	private final LocalFileStorage files;
	private final LocalFileDeleter deleter = new LocalFileDeleter();
	private final SaveRecoveryJournal recovery;

	public FileSystemStorage(PocketFilesConfig config) {
		this.directories = new StorageDirectories(config);
		this.files = new LocalFileStorage(
				new TempFileWriter(this.directories, config.getMaxFileSizeBytes()),
				FilePathStrategyFactory.at(config.getFilePathLayout()),
				new FinalFileMover(this.directories));
		this.recovery = new SaveRecoveryJournal(this.directories);
	}

	@Override
	public void initialize() throws IOException {
		new StorageInitializer(this.directories).initialize();
	}

	@Override
	public void recover(MetadataStore metadataStore) throws IOException {
		this.recovery.recover(metadataStore);
	}

	@Override
	public StagedFile stage(InputStream input, String originalName) throws IOException {
		return this.files.stage(input, originalName);
	}

	@Override
	public StoredFile plan(StagedFile staged, LocalDateTime dateTime) {
		return this.files.plan(staged, dateTime);
	}

	@Override
	public SaveIntent record(UUID usageId, StagedFile staged, StoredFile candidate) throws IOException {
		return this.recovery.record(usageId, staged, candidate);
	}

	@Override
	public void publish(StagedFile staged, StoredFile candidate) throws IOException {
		this.files.publish(staged, candidate);
	}

	@Override
	public void deleteIfExists(StagedFile staged) throws IOException {
		this.deleter.deleteIfExists(staged);
	}

	@Override
	public void deleteIfExists(StoredFile stored) throws IOException {
		this.deleter.deleteIfExists(stored);
	}

	@Override
	public Path resolve(String relativePath) {
		return this.directories.resolveFilePath(relativePath);
	}

	@Override
	public Path requireExisting(String relativePath) throws IOException {
		var path = this.resolve(relativePath);
		if (!Files.isRegularFile(path)) throw new NoSuchFileException(path.toString());
		return path;
	}

	@Override
	public void requireReusable(StoredFile stored) throws IOException {
		var attributes = Files.readAttributes(stored.absolutePath(), BasicFileAttributes.class,
				LinkOption.NOFOLLOW_LINKS);
		if (!attributes.isRegularFile() || attributes.size() != stored.sizeBytes()) {
			throw new IOException("Stored content is not a regular file of the recorded size");
		}
	}
}
