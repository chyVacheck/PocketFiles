/**
 * @file FilePathStrategy.java
 * @module pocket-files-filesystem
 * @description Defines how a storage layout builds physical file paths.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

/**
 * Represents a strategy used to generate storage-relative paths for physical
 * files.
 *
 * <p>
 * Each implementation uses the data required by its corresponding
 * {@code FilePathLayout}. Date-based and SHA-256-based strategies therefore
 * expose separate, type-specific path generation methods.
 */
public sealed interface FilePathStrategy
		permits DateFilePathStrategy, Sha256FilePathStrategy {
}
