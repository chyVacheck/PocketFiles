/**
 * @file FilePathLayout.java
 * @module pocket-files-core
 * @description Defines the supported configuration variants for storage layouts.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

/**
 * Defines the configuration of a directory layout used to store physical files.
 *
 * <p>
 * Each implementation describes one method of generating storage-relative
 * paths. For example, files may be distributed using date components or
 * configurable segments of their SHA-256 hash.
 *
 * <p>
 * A file path layout contains only configuration data. The actual path
 * generation is performed by the corresponding path strategy.
 *
 * <p>
 * The selected layout applies to the entire PocketFiles storage and should
 * remain unchanged while that storage is in use. Changing the layout requires
 * an explicit storage migration.
 */
public sealed interface FilePathLayout
		permits DateFilePathLayout, Sha256FilePathLayout {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the type of this file path layout.
	 *
	 * <p>
	 * The returned type can be used to select the corresponding path generation
	 * strategy and to persist the selected layout in the storage configuration.
	 *
	 * @return the file path layout type
	 */
	FilePathLayoutType getType();
}
