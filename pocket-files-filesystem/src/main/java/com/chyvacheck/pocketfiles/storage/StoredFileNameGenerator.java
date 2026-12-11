/**
 * @file StoredFileNameGenerator.java
 * @module pocket-files-filesystem
 * @description Builds generated names for stored physical files.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Generates deterministic storage file names for physical files.
 *
 * <p>
 * The physical file UUID is used as the base name. When an extension is
 * supplied, the resulting name has the format {@code uuid.extension}.
 * Otherwise, the file is stored using only its UUID.
 *
 * <p>
 * The original uploaded file name is intentionally not included in the stored
 * file name.
 */
public final class StoredFileNameGenerator {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents creation of utility class instances.
	 */
	private StoredFileNameGenerator() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Generates a stored file name from a physical file UUID and an optional
	 * extension.
	 *
	 * <p>
	 * The extension is trimmed, converted to lowercase using
	 * {@link Locale#ROOT} and may be supplied either with or without a leading
	 * dot.
	 *
	 * <p>
	 * Examples:
	 * <ul>
	 * <li>{@code generate(uuid, "PNG")} produces {@code uuid.png}</li>
	 * <li>{@code generate(uuid, ".pdf")} produces {@code uuid.pdf}</li>
	 * <li>{@code generate(uuid, null)} produces {@code uuid}</li>
	 * </ul>
	 *
	 * @param physicalFileUuid the UUID used as the base of the stored file name
	 * @param extension        the file extension with or without a leading dot, or
	 *                         {@code null} when the file has no extension
	 * @return the generated stored file name
	 * @throws NullPointerException if {@code physicalFileUuid} is {@code null}
	 */
	public static String generate(UUID physicalFileUuid, String extension) {
		Objects.requireNonNull(
				physicalFileUuid,
				"physicalFileUuid must not be null");

		if (extension == null
				|| extension.isBlank()) {
			return physicalFileUuid.toString();
		}

		String normalizedExtension = normalizeExtension(extension);

		if (normalizedExtension.isBlank()) {
			return physicalFileUuid.toString();
		}

		return physicalFileUuid + "." + normalizedExtension;
	}

	/**
	 * Normalizes a file extension for use in a stored file name.
	 *
	 * @param extension the extension to normalize
	 * @return the trimmed lowercase extension without its leading dot
	 */
	private static String normalizeExtension(String extension) {
		String trimmed = extension.trim();

		if (trimmed.startsWith(".")) {
			trimmed = trimmed.substring(1);
		}

		return trimmed.toLowerCase(Locale.ROOT);
	}
}
