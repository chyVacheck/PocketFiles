/**
 * @file ContentStorageProvider.java
 * @module pocket-files-core
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/** Discovers the default content adapter without a dependency from core to its implementation. */
public interface ContentStorageProvider {
	ContentStorage createStorage(PocketFilesConfig config);
}
