package com.chyvacheck.pocketfiles.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * Calculates SHA-256 hashes for files stored on the local file system.
 *
 * <p>
 * File content is read incrementally using a fixed-size buffer, so the entire
 * file does not need to be loaded into memory.
 *
 * <p>
 * The resulting hash is represented as a lowercase hexadecimal string.
 */
public final class Sha256Calculator {

	/**
	 * Size of the buffer used while reading file content.
	 */
	private static final int BUFFER_SIZE = 8192;

	/**
	 * Creates a stateless SHA-256 calculator.
	 */
	public Sha256Calculator() {
	}

	/**
	 * Calculates the SHA-256 hash of a file.
	 *
	 * @param filePath the path of the file whose hash should be calculated
	 * @return the SHA-256 hash as a lowercase hexadecimal string
	 * @throws NullPointerException  if {@code filePath} is {@code null}
	 * @throws IOException           if the file cannot be opened or read
	 * @throws IllegalStateException if the SHA-256 algorithm is not available
	 *                               in the current Java runtime
	 */
	public String calculate(Path filePath) throws IOException {
		Objects.requireNonNull(
				filePath,
				"filePath must not be null");

		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");

			try (InputStream inputStream = Files.newInputStream(filePath)) {
				byte[] buffer = new byte[BUFFER_SIZE];

				int bytesRead;

				while ((bytesRead = inputStream.read(buffer)) != -1) {
					digest.update(buffer, 0, bytesRead);
				}
			}

			byte[] hashBytes = digest.digest();

			return toHex(hashBytes);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(
					"SHA-256 algorithm is not available",
					exception);
		}
	}

	/**
	 * Converts a byte array to a lowercase hexadecimal string.
	 *
	 * @param bytes the bytes to convert
	 * @return the lowercase hexadecimal representation
	 */
	private static String toHex(byte[] bytes) {
		StringBuilder builder = new StringBuilder(bytes.length * 2);

		for (byte item : bytes) {
			builder.append(String.format("%02x", item));
		}

		return builder.toString();
	}
}
