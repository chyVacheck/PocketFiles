/**
 * @file TempFileWriter.java
 * @module pocket-files-filesystem
 * @description Stages uploads while counting bytes and computing SHA-256.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.util.HexFormat;
import java.util.Objects;

import com.chyvacheck.pocketfiles.service.FileSizeLimitExceededException;

/**
 * Writes incoming file content to the PocketFiles temporary storage
 * directory.
 *
 * <p>
 * Each invocation creates a uniquely named temporary file and copies all
 * bytes from the supplied input stream into it, computing size and SHA-256 in
 * the same pass. The returned file remains in
 * temporary storage until it is moved or deleted by another storage
 * component.
 *
 * <p>
 * This class does not close the supplied input stream. Stream lifecycle
 * management remains the responsibility of the caller.
 */
public final class TempFileWriter {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int BUFFER_SIZE = 64 * 1024;

	/**
	 * ? === === === Fields === === ===
	 */

	private final StorageDirectories storageDirectories;
	private final long maxFileSizeBytes;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a temporary file writer.
	 *
	 * @param storageDirectories the storage directory resolver used to locate
	 *                           the temporary directory
	 * @throws NullPointerException if {@code storageDirectories} is
	 *                              {@code null}
	 */
	public TempFileWriter(StorageDirectories storageDirectories) {
		this(storageDirectories, Long.MAX_VALUE);
	}

	/**
	 * Creates a temporary file writer with an inclusive size limit.
	 *
	 * @param storageDirectories resolver for the temporary directory
	 * @param maxFileSizeBytes maximum accepted size in bytes
	 * @throws IllegalArgumentException if the limit is negative
	 * @since 0.2.0
	 */
	public TempFileWriter(StorageDirectories storageDirectories, long maxFileSizeBytes) {
		if (maxFileSizeBytes < 0) {
			throw new IllegalArgumentException("maxFileSizeBytes must not be negative");
		}
		this.maxFileSizeBytes = maxFileSizeBytes;
		this.storageDirectories = Objects.requireNonNull(
				storageDirectories,
				"storageDirectories must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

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
		return writeWithSha256(inputStream).path();
	}

	/**
	 * Copies the stream in bounded chunks and computes metadata from the bytes written.
	 * The caller still owns the input stream.
	 *
	 * @param inputStream file content to stage
	 * @return the completed temporary file, byte count and SHA-256
	 * @throws IOException if the temporary file cannot be created or written
	 */
	WrittenFile writeWithSha256(InputStream inputStream) throws IOException {
		Objects.requireNonNull(inputStream, "inputStream must not be null");
		var digest = Sha256Calculator.newDigest();
		Path tempFilePath = Files.createTempFile(
				this.storageDirectories.getTempDirectory(),
				"pocket-files-",
				".tmp");

		try {
			long sizeBytes = 0;
			byte[] buffer = new byte[BUFFER_SIZE];
			try (var output = new DigestOutputStream(Files.newOutputStream(tempFilePath), digest)) {
				while (true) {
					long remaining = this.maxFileSizeBytes - sizeBytes;
					// One extra byte is enough to distinguish exact size from overflow.
					int readLimit = remaining < buffer.length ? (int) remaining + 1 : buffer.length;
					int bytesRead = inputStream.read(buffer, 0, readLimit);
					if (bytesRead == -1)
						break;
					if (bytesRead == 0) {
						int next = inputStream.read();
						if (next == -1)
							break;
						buffer[0] = (byte) next;
						bytesRead = 1;
					}
					if (bytesRead > remaining) {
						throw new FileSizeLimitExceededException(this.maxFileSizeBytes);
					}
					output.write(buffer, 0, bytesRead);
					sizeBytes += bytesRead;
				}
			}
			return new WrittenFile(tempFilePath, sizeBytes, HexFormat.of().formatHex(digest.digest()));
		} catch (IOException | RuntimeException failure) {
			deleteAfterFailure(tempFilePath, failure);
			throw failure;
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Metadata for the temporary output once its stream has closed successfully.
	 */
	record WrittenFile(Path path, long sizeBytes, String sha256) {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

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
