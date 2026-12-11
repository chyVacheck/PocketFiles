/**
 * @file FileSystemStorageProvider.java
 * @module pocket-files-filesystem
 * @description Creates the filesystem content adapter from configuration.
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Supplies the default content adapter for the PocketFiles facade.
 */
public final class FileSystemStorageProvider implements ContentStorageProvider {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates the filesystem content adapter for this configuration.
	 */
	@Override
	public ContentStorage createStorage(PocketFilesConfig config) {
		return new FileSystemStorage(config);
	}
}
