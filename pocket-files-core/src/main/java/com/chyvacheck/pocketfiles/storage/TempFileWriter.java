package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Writes incoming file content to the PocketFiles temporary storage
 * directory.
 *
 * <p>
 * Each invocation creates a uniquely named temporary file and copies all
 * bytes from the supplied input stream into it. The returned file remains in
 * temporary storage until it is moved or deleted by another storage
 * component.
 *
 * <p>
 * This class does not close the supplied input stream. Stream lifecycle
 * management remains the responsibility of the caller.
 */
public final class TempFileWriter {

	private final StorageDirectories storageDirectories;

	/**
	 * Creates a temporary file writer.
	 *
	 * @param storageDirectories the storage directory resolver used to locate
	 *                           the temporary directory
	 * @throws NullPointerException if {@code storageDirectories} is
	 *                              {@code null}
	 */
	public TempFileWriter(StorageDirectories storageDirectories) {
		this.storageDirectories = Objects.requireNonNull(
				storageDirectories,
				"storageDirectories must not be null");
	}

	/**
	 * Writes all content from an input stream to a newly created temporary
	 * file.
	 *
	 * <p>
	 * The temporary file is created inside the PocketFiles temporary
	 * directory with a generated name beginning with {@code pocket-files-}
	 * and ending with {@code .tmp}.
	 *
	 * @param inputStream the input stream whose content will be written
	 * @return the absolute path of the created temporary file
	 * @throws NullPointerException if {@code inputStream} is {@code null}
	 * @throws IOException          if the temporary file cannot be created or the
	 *                              stream content cannot be copied
	 */
	public Path write(InputStream inputStream) throws IOException {
		Objects.requireNonNull(
				inputStream,
				"inputStream must not be null");

		Path tempDirectory = this.storageDirectories.getTempDirectory();

		Path tempFilePath = Files.createTempFile(
				tempDirectory,
				"pocket-files-",
				".tmp");

		try {
			Files.copy(inputStream, tempFilePath, StandardCopyOption.REPLACE_EXISTING);
			return tempFilePath;
		} catch (IOException | RuntimeException failure) {
			deleteAfterFailure(tempFilePath, failure);
			throw failure;
		}
	}

	/**
	 * Removes an incomplete staged file without hiding the original failure.
	 *
	 * @param path    temporary path owned by this staging operation
	 * @param failure error raised while staging the file
	 */
	static void deleteAfterFailure(Path path, Exception failure) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException | SecurityException cleanupFailure) {
			failure.addSuppressed(cleanupFailure);
		}
	}
}
