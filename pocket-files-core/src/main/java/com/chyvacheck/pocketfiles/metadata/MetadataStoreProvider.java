/**
 * @file MetadataStoreProvider.java
 * @module pocket-files-core
 * @description Discovers and creates a configured metadata adapter.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Discovers the default store when the caller does not supply one explicitly.
 */
public interface MetadataStoreProvider {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates an uninitialized store for the given PocketFiles configuration.
	 */
	MetadataStore createStore(PocketFilesConfig config);
}
