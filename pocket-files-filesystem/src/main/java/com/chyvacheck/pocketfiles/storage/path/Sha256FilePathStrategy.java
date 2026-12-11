/**
 * @file Sha256FilePathStrategy.java
 * @module pocket-files-filesystem
 * @description Distributes physical files using SHA-256 directory prefixes.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import com.chyvacheck.pocketfiles.storage.StoredFileNameGenerator;

/**
 * Generates SHA-256-based storage-relative paths for physical files.
 *
 * <p>
 * Consecutive segments of the file's SHA-256 hash are used as directory names.
 * Segment lengths are defined by the supplied
 * {@link Sha256FilePathLayout}.
 *
 * <p>
 * For example, segment lengths {@code [2, 2, 1]} and a hash beginning with
 * {@code ab4f7} produce:
 *
 * <pre>
 * ab / 4f / 7 / physical - file - uuid.pdf
 * </pre>
 */
public final class Sha256FilePathStrategy implements FilePathStrategy {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Pattern matching a hexadecimal SHA-256 representation.
	 */
	private static final Pattern SHA256_PATTERN = Pattern.compile("[0-9a-fA-F]{64}");

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * SHA-256-based layout configuration.
	 */
	private final Sha256FilePathLayout layout;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a SHA-256-based file path strategy.
	 *
	 * @param layout SHA-256 layout configuration
	 * @throws NullPointerException if {@code layout} is {@code null}
	 */
	private Sha256FilePathStrategy(
			Sha256FilePathLayout layout) {

		this.layout = Objects.requireNonNull(
				layout,
				"layout must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a SHA-256-based file path strategy using the supplied layout.
	 *
	 * @param layout SHA-256 layout configuration
	 * @return a new SHA-256-based file path strategy
	 * @throws NullPointerException if {@code layout} is {@code null}
	 */
	public static Sha256FilePathStrategy at(
			Sha256FilePathLayout layout) {

		return new Sha256FilePathStrategy(layout);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Generates a storage-relative path for a physical file.
	 *
	 * @param physicalFileUuid UUID used as the stored file name
	 * @param extension        file extension with or without a leading dot, or
	 *                         {@code null} when the file has no extension
	 * @param sha256           hexadecimal SHA-256 hash of the physical file
	 * @return generated storage-relative path
	 * @throws NullPointerException     if {@code physicalFileUuid} or
	 *                                  {@code sha256} is {@code null}
	 * @throws IllegalArgumentException if {@code sha256} is not a valid
	 *                                  hexadecimal SHA-256 value
	 */
	public String generateRelativePath(
			UUID physicalFileUuid,
			String extension,
			String sha256) {

		Objects.requireNonNull(
				physicalFileUuid,
				"physicalFileUuid must not be null");

		Objects.requireNonNull(
				sha256,
				"sha256 must not be null");

		String normalizedSha256 = normalizeSha256(sha256);

		String fileName = StoredFileNameGenerator.generate(
				physicalFileUuid,
				extension);

		List<String> pathParts = new ArrayList<>();

		int offset = 0;

		for (Integer segmentLength : this.layout.segmentLengths()) {
			int endIndex = offset + segmentLength;

			pathParts.add(
					normalizedSha256.substring(
							offset,
							endIndex));

			offset = endIndex;
		}

		pathParts.add(fileName);

		return String.join("/", pathParts);
	}

	/**
	 * Validates and normalizes a SHA-256 value.
	 *
	 * @param sha256 SHA-256 value to validate
	 * @return lowercase SHA-256 value
	 * @throws IllegalArgumentException if the supplied value is invalid
	 */
	private String normalizeSha256(
			String sha256) {

		if (!SHA256_PATTERN.matcher(sha256).matches()) {
			throw new IllegalArgumentException(
					"sha256 must contain exactly 64 hexadecimal characters");
		}

		return sha256.toLowerCase(Locale.ROOT);
	}
}
