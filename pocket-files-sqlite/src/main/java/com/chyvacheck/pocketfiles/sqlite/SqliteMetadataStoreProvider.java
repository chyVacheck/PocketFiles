/**
 * @file SqliteMetadataStoreProvider.java
 * @module pocket-files-sqlite
 * @description Creates the SQLite metadata adapter from configuration.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.sqlite;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.MetadataStoreProvider;

/**
 * Makes SQLite available to the default PocketFiles factory.
 */
public final class SqliteMetadataStoreProvider implements MetadataStoreProvider {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates the SQLite metadata adapter using the supplied configuration.
	 */
	@Override
	public MetadataStore createStore(PocketFilesConfig config) {
		return new SqliteMetadataStore(config);
	}
}
