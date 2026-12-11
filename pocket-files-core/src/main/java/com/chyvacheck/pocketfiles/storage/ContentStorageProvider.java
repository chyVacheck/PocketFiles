/**
 * @file ContentStorageProvider.java
 * @module pocket-files-core
 * @description Creates the configured file-content adapter.
 * @author chyVacheck
 * @since 0.2.0
 */
package com.chyvacheck.pocketfiles.storage;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Discovers the default content adapter without a dependency from core to its implementation.
 */
public interface ContentStorageProvider {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates the filesystem content adapter for this configuration.
	 */
	ContentStorage createStorage(PocketFilesConfig config);
}
