package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;

/**
 * Deletes staged and stored files from local storage.
 *
 * <p>
 * Deletion is idempotent: no exception is raised when the target file does
 * not exist.
 */
public final class LocalFileDeleter {

	/**
	 * Creates a stateless local file deleter.
	 */
	public LocalFileDeleter() {
	}

	/**
	 * Deletes a stored file from disk when it exists.
	 *
	 * @param storedFile the stored file to delete
	 * @throws NullPointerException if {@code storedFile} is {@code null}
	 * @throws IOException          if the file exists but cannot be deleted
	 */
	public void deleteIfExists(StoredFile storedFile) throws IOException {
		Objects.requireNonNull(
				storedFile,
				"storedFile must not be null");

		Files.deleteIfExists(storedFile.absolutePath());
	}

	/**
	 * Deletes a staged temporary file from disk when it exists.
	 *
	 * @param stagedFile the staged file to delete
	 * @throws NullPointerException if {@code stagedFile} is {@code null}
	 * @throws IOException          if the file exists but cannot be deleted
	 */
	public void deleteIfExists(StagedFile stagedFile) throws IOException {
		Objects.requireNonNull(
				stagedFile,
				"stagedFile must not be null");

		Files.deleteIfExists(stagedFile.tempFilePath());
	}
}
