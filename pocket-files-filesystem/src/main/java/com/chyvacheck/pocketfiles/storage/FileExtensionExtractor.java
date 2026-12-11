/**
 * @file FileExtensionExtractor.java
 * @module pocket-files-filesystem
 * @description Extracts and normalizes the extension of a supplied filename.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import java.util.Locale;

/**
 * Provides utility operations for extracting file extensions from original
 * file names.
 *
 * <p>
 * Extensions are extracted from the part after the final dot and normalized
 * to lowercase using {@link Locale#ROOT}.
 *
 * <p>
 * Hidden files whose names begin with a dot, such as {@code .env}, are treated
 * as files without an extension.
 */
public final class FileExtensionExtractor {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents creation of utility class instances.
	 */
	private FileExtensionExtractor() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Extracts and normalizes the extension from the supplied file name.
	 *
	 * <p>
	 * For file names containing multiple dots, only the part after the final
	 * dot is returned. For example, {@code archive.tar.gz} produces
	 * {@code gz}.
	 *
	 * @param originalName the original file name
	 * @return the lowercase file extension without the leading dot, or
	 *         {@code null} when the name is null, blank, has no extension,
	 *         represents a hidden file or ends with a dot
	 */
	public static String extract(String originalName) {
		if (originalName == null
				|| originalName.isBlank()) {
			return null;
		}

		String trimmedName = originalName.trim();

		int lastDotIndex = trimmedName.lastIndexOf('.');

		if (lastDotIndex == -1) {
			return null;
		}

		if (lastDotIndex == 0) {
			return null;
		}

		if (lastDotIndex == trimmedName.length() - 1) {
			return null;
		}

		String extension = trimmedName.substring(lastDotIndex + 1);

		return extension.toLowerCase(Locale.ROOT);
	}
}
