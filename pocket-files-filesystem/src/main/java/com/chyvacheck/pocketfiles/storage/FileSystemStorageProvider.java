/**
 * @file FileSystemStorageProvider.java
 * @module pocket-files-filesystem
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/** Supplies the default content adapter for the PocketFiles facade. */
public final class FileSystemStorageProvider implements ContentStorageProvider {
	@Override
	public ContentStorage createStorage(PocketFilesConfig config) {
		return new FileSystemStorage(config);
	}
}
