/**
 * @file LocalFileStorage.java
 * @module pocket-files-filesystem
 * @description Coordinates staging, path selection and publication on disk.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import com.chyvacheck.pocketfiles.storage.path.DateFilePathStrategy;
import com.chyvacheck.pocketfiles.storage.path.FilePathStrategy;
import com.chyvacheck.pocketfiles.storage.path.Sha256FilePathStrategy;

/**
 * Coordinates local file staging and final storage operations.
 *
 * <p>
 * Saving a file is divided into two steps:
 * <ol>
 * <li>
 * {@link #stage(InputStream, String)} writes the incoming content to a
 * temporary file while calculating size and SHA-256.
 * </li>
 * <li>
 * {@link #store(StagedFile, LocalDateTime)} assigns a physical file
 * UUID, generates the final relative path and moves the staged file to
 * its final location.
 * </li>
 * </ol>
 *
 * <p>
 * This class does not close input streams supplied to
 * {@link #stage(InputStream, String)}. Stream lifecycle management remains the
 * responsibility of the caller.
 */
public final class LocalFileStorage {

	/**
	 * ? === === === Fields === === ===
	 */

	private final TempFileWriter tempFileWriter;

	/**
	 * Strategy used to generate final storage-relative paths.
	 */
	private final FilePathStrategy filePathStrategy;

	private final FinalFileMover finalFileMover;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a local file storage coordinator.
	 *
	 * @param tempFileWriter   the component used to write incoming content to
	 *                         temporary storage
	 * @param filePathStrategy strategy used to generate final relative paths
	 * @param finalFileMover   the component used to move staged files to final
	 *                         storage
	 * @throws NullPointerException if any supplied dependency is {@code null}
	 */
	public LocalFileStorage(
			TempFileWriter tempFileWriter,
			FilePathStrategy filePathStrategy,
			FinalFileMover finalFileMover) {

		this.tempFileWriter = Objects.requireNonNull(
				tempFileWriter,
				"tempFileWriter must not be null");

		this.filePathStrategy = Objects.requireNonNull(
				filePathStrategy,
				"filePathStrategy must not be null");

		this.finalFileMover = Objects.requireNonNull(
				finalFileMover,
				"finalFileMover must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Writes incoming file content to temporary storage and calculates its
	 * storage metadata.
	 *
	 * <p>
	 * The original file name is trimmed before use. The returned staged file
	 * contains the normalized original name, extracted extension, file size,
	 * SHA-256 hash and temporary file path.
	 *
	 * @param inputStream  the stream containing the file content
	 * @param originalName the original file name
	 * @return metadata describing the staged temporary file
	 * @throws NullPointerException     if {@code inputStream} or
	 *                                  {@code originalName} is {@code null}
	 * @throws IllegalArgumentException if {@code originalName} is blank
	 * @throws IOException              if the temporary file cannot be created or written
	 */
	public StagedFile stage(
			InputStream inputStream,
			String originalName) throws IOException {

		Objects.requireNonNull(
				inputStream,
				"inputStream must not be null");
		Objects.requireNonNull(
				originalName,
				"originalName must not be null");

		String trimmedOriginalName = originalName.trim();

		if (trimmedOriginalName.isBlank()) {
			throw new IllegalArgumentException(
					"originalName must not be blank");
		}

		String extension = FileExtensionExtractor.extract(trimmedOriginalName);

		var written = this.tempFileWriter.writeWithSha256(inputStream);

		try {
			return StagedFile.at(
					trimmedOriginalName,
					extension,
					written.sizeBytes(),
					written.sha256(),
					written.path());
		} catch (RuntimeException failure) {
			TempFileWriter.deleteAfterFailure(written.path(), failure);
			throw failure;
		}
	}

	/**
	 * Moves a staged file to its final local storage location.
	 *
	 * <p>
	 * A new UUID is generated for the physical file. The supplied date and time
	 * are used to generate its date-based relative path.
	 *
	 * @param stagedFile the staged file to move to final storage
	 * @param dateTime   the date and time used to generate the final path
	 * @return metadata describing the stored physical file
	 * @throws NullPointerException if {@code stagedFile} or {@code dateTime} is
	 *                              {@code null}
	 * @throws IOException          if the final directories cannot be created or
	 *                              the
	 *                              staged file cannot be moved
	 */
	public StoredFile store(StagedFile stagedFile, LocalDateTime dateTime) throws IOException {
		var candidate = this.plan(stagedFile, dateTime);
		this.publish(stagedFile, candidate);
		return candidate;
	}

	/**
	 * Plans an immutable destination without moving the staged content.
	 */
	public StoredFile plan(StagedFile stagedFile, LocalDateTime dateTime) {
		Objects.requireNonNull(
				stagedFile,
				"stagedFile must not be null");
		Objects.requireNonNull(
				dateTime,
				"dateTime must not be null");

		UUID physicalFileUuid = UUID.randomUUID();

		String relativePath = this.generateRelativePath(
				physicalFileUuid,
				stagedFile,
				dateTime);

		Path absolutePath = this.finalFileMover.resolve(relativePath);

		return StoredFile.at(
				physicalFileUuid,
				stagedFile.originalName(),
				relativePath,
				stagedFile.extension(),
				stagedFile.sizeBytes(),
				stagedFile.sha256(),
				absolutePath);
	}

	/**
	 * Publishes a staged file under the already recorded candidate path.
	 */
	public void publish(StagedFile stagedFile, StoredFile candidate) throws IOException {
		this.finalFileMover.move(stagedFile.tempFilePath(), candidate.relativePath());
	}

	/**
	 * Generates the final storage-relative path using the configured strategy.
	 *
	 * @param physicalFileUuid physical file UUID used as the stored file name
	 * @param stagedFile       staged file containing extension and SHA-256 metadata
	 * @param dateTime         date and time used by date-based strategies
	 * @return generated storage-relative path
	 */
	private String generateRelativePath(
			UUID physicalFileUuid,
			StagedFile stagedFile,
			LocalDateTime dateTime) {

		return switch (this.filePathStrategy) {
			case DateFilePathStrategy strategy ->
				strategy.generateRelativePath(
						physicalFileUuid,
						stagedFile.extension(),
						dateTime);

			case Sha256FilePathStrategy strategy ->
				strategy.generateRelativePath(
						physicalFileUuid,
						stagedFile.extension(),
						stagedFile.sha256());
		};
	}
}
